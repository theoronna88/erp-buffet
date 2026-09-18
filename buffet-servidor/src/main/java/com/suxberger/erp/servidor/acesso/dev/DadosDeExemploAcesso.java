package com.suxberger.erp.servidor.acesso.dev;

import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.ConfiguracaoGaveta;
import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.ConfiguracaoImpressao;
import com.suxberger.erp.contrato.hardware.ConfiguracaoTela;
import com.suxberger.erp.contrato.hardware.HardwareDetectado;
import com.suxberger.erp.servidor.acesso.terminal.Segredos;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Dados de exemplo do perfil {@code dev} (seção 14.5 do plano): um operador por papel com PIN conhecido, três
 * terminais já pareados com chaves fixas (os {@code terminal-dev-N.properties} do repositório) e impressoras de
 * exemplo. Idempotente: não duplica nada ao reiniciar.
 */
@Component
@Profile("dev")
@Order(10)
class DadosDeExemploAcesso implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DadosDeExemploAcesso.class);

    static final UUID PAPEL_BALANCA = UUID.fromString("01920000-0000-7000-8000-000000000001");
    static final UUID PAPEL_CAIXA = UUID.fromString("01920000-0000-7000-8000-000000000002");
    static final UUID PAPEL_GERENTE = UUID.fromString("01920000-0000-7000-8000-000000000003");
    static final UUID PAPEL_SUPORTE = UUID.fromString("01920000-0000-7000-8000-000000000004");
    static final UUID PAPEL_COZINHA = UUID.fromString("01920000-0000-7000-8000-000000000005");

    static final UUID TERMINAL_BALANCA = UUID.fromString("01920000-0000-7000-8000-0000000000d1");
    static final UUID TERMINAL_CAIXA = UUID.fromString("01920000-0000-7000-8000-0000000000d2");
    static final UUID TERMINAL_GERENCIA = UUID.fromString("01920000-0000-7000-8000-0000000000d3");

    static final UUID TERMICA_CAIXA = UUID.fromString("01920000-0000-7000-8000-0000000000e1");
    static final UUID USB_BALANCA = UUID.fromString("01920000-0000-7000-8000-0000000000e2");
    static final UUID A4_ESCRITORIO = UUID.fromString("01920000-0000-7000-8000-0000000000e3");

    private final JdbcClient jdbc;
    private final PasswordEncoder codificador;
    private final JsonMapper json;

    DadosDeExemploAcesso(JdbcClient jdbc, PasswordEncoder codificador, JsonMapper json) {
        this.jdbc = jdbc;
        this.codificador = codificador;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        operador("01920000-0000-7000-8000-0000000000a1", "Bruna (Balança)", "1111", PAPEL_BALANCA);
        operador("01920000-0000-7000-8000-0000000000a2", "Carlos (Caixa)", "2222", PAPEL_CAIXA);
        operador("01920000-0000-7000-8000-0000000000a3", "Gabriela (Gerente)", "3333", PAPEL_GERENTE);
        operador("01920000-0000-7000-8000-0000000000a4", "Sérgio (Suporte)", "4444", PAPEL_SUPORTE);
        operador("01920000-0000-7000-8000-0000000000a5", "Cida (Cozinha)", "5555", PAPEL_COZINHA);

        terminal(TERMINAL_BALANCA, "Balança", "dev-chave-terminal-1", TelaInicial.BALANCA);
        terminal(TERMINAL_CAIXA, "Caixa", "dev-chave-terminal-2", TelaInicial.CAIXA);
        terminal(TERMINAL_GERENCIA, "Gerência", "dev-chave-terminal-3", TelaInicial.MENU);

        impressora(TERMICA_CAIXA, "Térmica Caixa", "TERMICA_REDE", "127.0.0.1", 9100, null, null, true);
        impressora(USB_BALANCA, "Térmica Balança (USB)", "TERMICA_SERIAL", null, null, TERMINAL_BALANCA, "COM4", true);
        impressora(A4_ESCRITORIO, "A4 Escritório", "A4", "127.0.0.1", null, null, null, false);

        configurar(
                TERMINAL_BALANCA,
                ConfiguracaoBalanca.simulada(),
                new ConfiguracaoImpressao(USB_BALANCA, USB_BALANCA, null),
                ConfiguracaoGaveta.nenhuma(),
                List.of("COM1", "COM4"));
        configurar(
                TERMINAL_CAIXA,
                ConfiguracaoBalanca.nenhuma(),
                new ConfiguracaoImpressao(TERMICA_CAIXA, TERMICA_CAIXA, A4_ESCRITORIO),
                new ConfiguracaoGaveta(TERMICA_CAIXA),
                List.of("COM1"));
        configurar(
                TERMINAL_GERENCIA,
                ConfiguracaoBalanca.simulada(),
                new ConfiguracaoImpressao(TERMICA_CAIXA, TERMICA_CAIXA, A4_ESCRITORIO),
                new ConfiguracaoGaveta(TERMICA_CAIXA),
                List.of());
        log.info("Perfil dev: dados de exemplo de acesso prontos (PINs 1111, 2222, 3333, 4444, 5555)");
    }

    private void operador(String id, String nome, String pin, UUID papel) {
        int inseridos = jdbc.sql("""
                        INSERT INTO acesso_operador (id, nome, pin_hash, ativo, versao, criado_em, atualizado_em)
                        VALUES (:id, :nome, :pin, TRUE, 0, now(), now()) ON CONFLICT (id) DO NOTHING
                        """)
                .param("id", UUID.fromString(id))
                .param("nome", nome)
                .param("pin", codificador.encode(pin))
                .update();
        if (inseridos == 1) {
            jdbc.sql("INSERT INTO acesso_operador_papel (operador_id, papel_id) VALUES (:id, :papel)")
                    .param("id", UUID.fromString(id))
                    .param("papel", papel)
                    .update();
        }
    }

    private void terminal(UUID id, String nome, String chave, TelaInicial telaInicial) {
        jdbc.sql("""
                        INSERT INTO acesso_terminal (id, nome, chave_hash, ativo, tela_inicial, configuracao_hardware,
                            hardware_detectado, versao, criado_em, atualizado_em)
                        VALUES (:id, :nome, :chave, TRUE, :tela, CAST(:config AS jsonb), CAST(:detectado AS jsonb),
                            0, now(), now())
                        ON CONFLICT (id) DO NOTHING
                        """)
                .param("id", id)
                .param("nome", nome)
                .param("chave", Segredos.hash(chave))
                .param("tela", telaInicial.name())
                .param("config", json.writeValueAsString(ConfiguracaoHardware.padrao()))
                .param("detectado", json.writeValueAsString(HardwareDetectado.vazio()))
                .update();
    }

    private void impressora(
            UUID id,
            String nome,
            String tipo,
            String ip,
            Integer porta,
            UUID terminal,
            String portaSerial,
            boolean gaveta) {
        jdbc.sql("""
                        INSERT INTO acesso_impressora (id, nome, tipo, ativa, ip, porta, terminal_id, porta_serial, baud,
                            colunas, cortar_papel, tem_gaveta, versao, criado_em, atualizado_em)
                        VALUES (:id, :nome, :tipo, TRUE, :ip, :porta, :terminal, :portaSerial, :baud, :colunas,
                            :cortar, :gaveta, 0, now(), now())
                        ON CONFLICT (id) DO NOTHING
                        """)
                .param("id", id)
                .param("nome", nome)
                .param("tipo", tipo)
                .param("ip", ip)
                .param("porta", porta)
                .param("terminal", terminal)
                .param("portaSerial", portaSerial)
                .param("baud", portaSerial == null ? null : 9600)
                .param("colunas", tipo.equals("A4") ? 80 : 48)
                .param("cortar", !tipo.equals("A4"))
                .param("gaveta", gaveta)
                .update();
    }

    /** Só configura terminais ainda sem configuração, para não desfazer o que foi mudado pela tela. */
    private void configurar(
            UUID terminal,
            ConfiguracaoBalanca balanca,
            ConfiguracaoImpressao impressao,
            ConfiguracaoGaveta gaveta,
            List<String> portas) {
        ConfiguracaoHardware configuracao =
                new ConfiguracaoHardware(balanca, impressao, gaveta, ConfiguracaoTela.padrao());
        jdbc.sql("""
                        UPDATE acesso_terminal
                           SET configuracao_hardware = CAST(:config AS jsonb),
                               hardware_detectado = CAST(:detectado AS jsonb)
                         WHERE id = :id AND configuracao_hardware = CAST(:padrao AS jsonb)
                        """)
                .param("config", json.writeValueAsString(configuracao))
                .param("detectado", json.writeValueAsString(new HardwareDetectado(portas, List.of())))
                .param("padrao", json.writeValueAsString(ConfiguracaoHardware.padrao()))
                .param("id", terminal)
                .update();
    }
}
