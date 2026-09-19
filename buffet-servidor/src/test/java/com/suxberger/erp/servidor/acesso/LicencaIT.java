package com.suxberger.erp.servidor.acesso;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.contrato.licenca.InstalarLicenca;
import com.suxberger.erp.contrato.licenca.SituacaoLicenca;
import com.suxberger.erp.licenca.ArquivoDeLicenca;
import com.suxberger.erp.licenca.Chaves;
import com.suxberger.erp.licenca.Licenca;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste.OperadorDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;

/** Licença exigida, com um par de chaves só de teste no lugar do da empresa. */
@TesteDeIntegracao
@TestPropertySource(properties = {"buffet.licenca.exigir=true", "buffet.licenca.chave-publica=" + LicencaIT.PUBLICA})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LicencaIT {

    static final String PUBLICA = "MCowBQYDK2VwAyEAG06Rl7NMW0c4mJaNq9SRkixAZnCKg0Otpqnk1BKbG9s=";
    static final String PRIVADA = "MC4CAQAwBQYDK2VwBCIEIOa6eokPI2sL4R8N2HHkrxEaL6st4Ba8uxU++XhwifOR";

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();
    private final LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
    private ClienteHttp cliente;
    private OperadorDeTeste gerente;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        gerente = acessos.novoOperador(GERENTE);
    }

    @Test
    @Order(1)
    void semLicencaNadaOperaMasOLoginEAConsultaSim() {
        TerminalDeTeste caixa = acessos.logado(acessos.novoOperador(CAIXA));

        SituacaoLicenca situacao = situacao(caixa);
        assertThat(situacao.estado()).isEqualTo(SituacaoLicenca.Estado.SEM_LICENCA);
        assertThat(situacao.bloqueada()).isTrue();
        assertThat(codigo(cliente.get("/api/v1/comandas/abertas", caixa.cabecalhos())))
                .isEqualTo("LICENCA_VENCIDA");
        assertThat(cliente.get("/api/v1/sessoes/atual", caixa.cabecalhos()).statusCode())
                .isEqualTo(200);
    }

    @Test
    @Order(2)
    void instalarExigePinDeQuemPodeEDesbloqueia() {
        TerminalDeTeste semOperador = acessos.novoTerminal();
        String conteudo = licenca(0, hoje.plusMonths(1), 5);

        assertThat(codigo(instalar(conteudo, semOperador))).isEqualTo("SEM_PERMISSAO");
        HttpResponse<String> instalada = instalar(conteudo, semOperador.withAutorizador(gerente.pin()));
        assertThat(instalada.statusCode()).as(instalada.body()).isEqualTo(200);
        assertThat(json.readValue(instalada.body(), SituacaoLicenca.class).estado())
                .isEqualTo(SituacaoLicenca.Estado.VALIDA);

        TerminalDeTeste caixa = acessos.logado(acessos.novoOperador(CAIXA));
        assertThat(cliente.get("/api/v1/comandas/abertas", caixa.cabecalhos()).statusCode())
                .isEqualTo(200);
    }

    @Test
    @Order(3)
    void licencaAdulteradaOuVencidaNaoEntra() {
        TerminalDeTeste terminal = acessos.novoTerminal().withAutorizador(gerente.pin());
        String boa = licenca(3, hoje.plusMonths(1), 0);
        String adulterada = "x" + boa;

        assertThat(codigo(instalar(adulterada, terminal))).isEqualTo("LICENCA_INVALIDA");
        assertThat(codigo(instalar(licenca(3, hoje.minusDays(10), 2), terminal)))
                .isEqualTo("LICENCA_INVALIDA");
    }

    /** Por último: deixa a licença no limite de terminais. */
    @Test
    @Order(5)
    void pertoDoVencimentoAvisaELimitaTerminais() {
        TerminalDeTeste terminal = acessos.novoTerminal().withAutorizador(gerente.pin());
        long ativos = jdbc.sql("SELECT count(*) FROM acesso_terminal WHERE ativo")
                .query(Long.class)
                .single();

        SituacaoLicenca situacao = json.readValue(
                instalar(licenca((int) ativos, hoje.plusDays(3), 2), terminal).body(), SituacaoLicenca.class);

        assertThat(situacao.estado()).isEqualTo(SituacaoLicenca.Estado.VENCENDO);
        assertThat(situacao.avisar()).isTrue();
        assertThat(situacao.mensagem()).startsWith("A licença do sistema vence em");
        assertThat(situacao.bloqueiaEm()).isEqualTo(hoje.plusDays(6));
        HttpResponse<String> pareamento = cliente.post(
                "/api/v1/instalacao/pareamento",
                json.writeValueAsString(new com.suxberger.erp.contrato.acesso.ParearTerminal(
                        TesteDeIntegracao.SENHA_INSTALACAO, "Mais um", null, "teste")),
                java.util.Map.of("Content-Type", "application/json"));
        assertThat(codigo(pareamento)).isEqualTo("LIMITE_DE_TERMINAIS");
    }

    @Test
    @Order(4)
    void emCarenciaAindaOpera() {
        TerminalDeTeste terminal = acessos.novoTerminal().withAutorizador(gerente.pin());

        SituacaoLicenca situacao = json.readValue(
                instalar(licenca(0, hoje.minusDays(1), 3), terminal).body(), SituacaoLicenca.class);

        assertThat(situacao.estado()).isEqualTo(SituacaoLicenca.Estado.EM_CARENCIA);
        assertThat(situacao.mensagem()).contains("O sistema para em");
        TerminalDeTeste caixa = acessos.logado(acessos.novoOperador(CAIXA));
        assertThat(cliente.get("/api/v1/comandas/abertas", caixa.cabecalhos()).statusCode())
                .isEqualTo(200);
    }

    private String licenca(int terminais, LocalDate validaAte, int carencia) {
        return ArquivoDeLicenca.emitir(
                new Licenca(UUID.randomUUID(), "Buffet de Teste", terminais, validaAte, carencia, hoje),
                Chaves.privada(PRIVADA));
    }

    private HttpResponse<String> instalar(String conteudo, TerminalDeTeste terminal) {
        return cliente.post(
                "/api/v1/licenca", json.writeValueAsString(new InstalarLicenca(conteudo)), terminal.cabecalhos());
    }

    private SituacaoLicenca situacao(TerminalDeTeste terminal) {
        return json.readValue(
                cliente.get("/api/v1/licenca", terminal.cabecalhos()).body(), SituacaoLicenca.class);
    }

    private String codigo(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class).codigo();
    }
}
