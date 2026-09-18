package com.suxberger.erp.servidor.acesso;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.BALANCA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.SUPORTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.ConfiguracaoDoTerminal;
import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.ConfiguracaoGaveta;
import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.ConfiguracaoImpressao;
import com.suxberger.erp.contrato.hardware.ConfiguracaoTela;
import com.suxberger.erp.contrato.hardware.HardwareDetectado;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.contrato.hardware.TipoBalanca;
import com.suxberger.erp.contrato.hardware.TipoImpressora;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.ClienteWsDeTeste;
import com.suxberger.erp.servidor.suporte.DadosDeTeste;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
class ConfiguracaoDeTerminalIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;
    private TerminalDeTeste suporte;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        suporte = acessos.logado(acessos.novoOperador(SUPORTE));
    }

    @Test
    void terminalRecemPareadoBuscaAPropriaConfiguracaoSemOperador() {
        TerminalDeTeste terminal = acessos.novoTerminal();

        ConfiguracaoDoTerminal eu = get("/api/v1/terminais/eu", terminal, ConfiguracaoDoTerminal.class);

        assertThat(eu.id()).isEqualTo(terminal.id());
        assertThat(eu.configuracao()).isEqualTo(ConfiguracaoHardware.padrao());
        assertThat(eu.impressoras()).isEmpty();
    }

    @Test
    void hardwareDetectadoFicaVisivelParaOSuporte() {
        TerminalDeTeste terminal = acessos.novoTerminal();
        HardwareDetectado detectado = new HardwareDetectado(List.of("COM1", "COM3"), List.of("EPSON TM-T20"));

        assertThat(cliente.put(
                                "/api/v1/terminais/eu/hardware-detectado",
                                json.writeValueAsString(detectado),
                                terminal.cabecalhos())
                        .statusCode())
                .isEqualTo(204);

        Terminal visto = get("/api/v1/terminais/" + terminal.id() + "/configuracao", suporte, Terminal.class);
        assertThat(visto.hardwareDetectado()).isEqualTo(detectado);
    }

    @Test
    void suporteAlteraOTerminalAPartirDeOutraMaquinaEEleEhAvisadoPeloWebSocket() throws Exception {
        TerminalDeTeste caixa = acessos.novoTerminal();
        Impressora termica = criarImpressora(rede(DadosDeTeste.nomeUnico("Térmica Caixa"), true));
        ConfiguracaoHardware nova = configuracao(
                ConfiguracaoBalanca.simulada(),
                new ConfiguracaoImpressao(termica.id(), termica.id(), null),
                new ConfiguracaoGaveta(termica.id()));

        try (ClienteWsDeTeste ws = new ClienteWsDeTeste(porta, caixa)) {
            HttpResponse<String> resposta = alterar(caixa.id(), nova);

            assertThat(resposta.statusCode()).isEqualTo(200);
            assertThat(ws.esperar("CONFIG_TERMINAL_ALTERADA")).isPresent();
        }
        ConfiguracaoDoTerminal eu = get("/api/v1/terminais/eu", caixa, ConfiguracaoDoTerminal.class);
        assertThat(eu.configuracao()).isEqualTo(nova);
        assertThat(eu.telaInicial()).isEqualTo(TelaInicial.CAIXA);
        assertThat(eu.impressoras()).extracting(Impressora::id).containsExactly(termica.id());
    }

    @Test
    void impressoraUsbDeOutroTerminalNaoPodeSerUsada() {
        TerminalDeTeste balanca = acessos.novoTerminal();
        TerminalDeTeste caixa = acessos.novoTerminal();
        Impressora usbDaBalanca = criarImpressora(serial(DadosDeTeste.nomeUnico("USB Balança"), balanca.id()));

        HttpResponse<String> resposta = alterar(
                caixa.id(),
                configuracao(
                        ConfiguracaoBalanca.nenhuma(),
                        new ConfiguracaoImpressao(usbDaBalanca.id(), null, null),
                        ConfiguracaoGaveta.nenhuma()));

        assertThat(codigo(resposta)).isEqualTo("CONFIGURACAO_INVALIDA");
        assertThat(alterar(
                                balanca.id(),
                                configuracao(
                                        ConfiguracaoBalanca.nenhuma(),
                                        new ConfiguracaoImpressao(null, usbDaBalanca.id(), null),
                                        ConfiguracaoGaveta.nenhuma()))
                        .statusCode())
                .isEqualTo(200);
    }

    @Test
    void finalidadesExigemOTipoCertoDeImpressora() {
        TerminalDeTeste terminal = acessos.novoTerminal();
        Impressora a4 = criarImpressora(new SalvarImpressora(
                DadosDeTeste.nomeUnico("A4"),
                TipoImpressora.A4,
                true,
                "192.168.0.60",
                null,
                null,
                null,
                null,
                80,
                false,
                false));
        Impressora semGaveta = criarImpressora(rede(DadosDeTeste.nomeUnico("Sem gaveta"), false));

        assertThat(codigo(alterar(
                        terminal.id(),
                        configuracao(
                                ConfiguracaoBalanca.nenhuma(),
                                new ConfiguracaoImpressao(a4.id(), null, null),
                                ConfiguracaoGaveta.nenhuma()))))
                .as("comprovante na A4")
                .isEqualTo("CONFIGURACAO_INVALIDA");
        assertThat(codigo(alterar(
                        terminal.id(),
                        configuracao(
                                ConfiguracaoBalanca.nenhuma(),
                                new ConfiguracaoImpressao(null, null, semGaveta.id()),
                                ConfiguracaoGaveta.nenhuma()))))
                .as("documento A4 na térmica")
                .isEqualTo("CONFIGURACAO_INVALIDA");
        assertThat(codigo(alterar(
                        terminal.id(),
                        configuracao(
                                ConfiguracaoBalanca.nenhuma(),
                                ConfiguracaoImpressao.nenhuma(),
                                new ConfiguracaoGaveta(semGaveta.id())))))
                .as("gaveta em térmica sem gaveta")
                .isEqualTo("CONFIGURACAO_INVALIDA");
    }

    @Test
    void balancaToledoExigePortaSerial() {
        ConfiguracaoBalanca semPorta =
                new ConfiguracaoBalanca(TipoBalanca.TOLEDO_PRT1, null, 9600, 20, 3, true, List.of(), null, 200, 0);

        HttpResponse<String> resposta = alterar(
                acessos.novoTerminal().id(),
                configuracao(semPorta, ConfiguracaoImpressao.nenhuma(), ConfiguracaoGaveta.nenhuma()));

        assertThat(codigo(resposta)).isEqualTo("CONFIGURACAO_INVALIDA");
    }

    @Test
    void listaDeImpressorasDeUmTerminalMostraAsDeRedeEAUsbDele() {
        TerminalDeTeste balanca = acessos.novoTerminal();
        TerminalDeTeste caixa = acessos.novoTerminal();
        Impressora deRede = criarImpressora(rede(DadosDeTeste.nomeUnico("Rede"), true));
        Impressora usbDaBalanca = criarImpressora(serial(DadosDeTeste.nomeUnico("USB"), balanca.id()));

        List<Impressora> doCaixa = cliente.get("/api/v1/impressoras?utilizaveisPor=" + caixa.id(), suporte.cabecalhos())
                .body()
                .transform(corpo -> json.readValue(corpo, new TypeReference<List<Impressora>>() {}));

        assertThat(doCaixa).extracting(Impressora::id).contains(deRede.id()).doesNotContain(usbDaBalanca.id());
    }

    @Test
    void alterarUmaImpressoraAvisaOsTerminaisQueAUsamEExcluirUmaEmUsoEhRecusado() throws Exception {
        TerminalDeTeste caixa = acessos.novoTerminal();
        SalvarImpressora dados = rede(DadosDeTeste.nomeUnico("Compartilhada"), true);
        Impressora termica = criarImpressora(dados);
        alterar(
                caixa.id(),
                configuracao(
                        ConfiguracaoBalanca.nenhuma(),
                        new ConfiguracaoImpressao(termica.id(), null, null),
                        ConfiguracaoGaveta.nenhuma()));

        try (ClienteWsDeTeste ws = new ClienteWsDeTeste(porta, caixa)) {
            SalvarImpressora novoIp = new SalvarImpressora(
                    dados.nome(), dados.tipo(), true, "192.168.0.99", 9100, null, null, null, 48, true, true);
            cliente.put("/api/v1/impressoras/" + termica.id(), json.writeValueAsString(novoIp), suporte.cabecalhos());

            assertThat(ws.esperar("CONFIG_TERMINAL_ALTERADA")).isPresent();
        }
        assertThat(codigo(cliente.delete("/api/v1/impressoras/" + termica.id(), suporte.cabecalhos())))
                .isEqualTo("IMPRESSORA_EM_USO");
    }

    @Test
    void operadorSemPermissaoNaoConfiguraTerminais() {
        TerminalDeTeste balanca = acessos.logado(acessos.novoOperador(BALANCA));

        HttpResponse<String> resposta = cliente.put(
                "/api/v1/terminais/" + balanca.id() + "/configuracao",
                json.writeValueAsString(new AlterarTerminal("x", TelaInicial.MENU, ConfiguracaoHardware.padrao())),
                balanca.cabecalhos());

        assertThat(codigo(resposta)).isEqualTo("SEM_PERMISSAO");
    }

    private HttpResponse<String> alterar(UUID terminalId, ConfiguracaoHardware configuracao) {
        AlterarTerminal alteracao = new AlterarTerminal("Caixa", TelaInicial.CAIXA, configuracao);
        return cliente.put(
                "/api/v1/terminais/" + terminalId + "/configuracao",
                json.writeValueAsString(alteracao),
                suporte.cabecalhos());
    }

    private Impressora criarImpressora(SalvarImpressora dados) {
        HttpResponse<String> resposta =
                cliente.post("/api/v1/impressoras", json.writeValueAsString(dados), suporte.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Impressora.class);
    }

    private static SalvarImpressora rede(String nome, boolean gaveta) {
        return new SalvarImpressora(
                nome, TipoImpressora.TERMICA_REDE, true, "192.168.0.50", null, null, null, null, 48, true, gaveta);
    }

    private static SalvarImpressora serial(String nome, UUID terminal) {
        return new SalvarImpressora(
                nome, TipoImpressora.TERMICA_SERIAL, true, null, null, terminal, "COM4", null, 48, true, true);
    }

    private static ConfiguracaoHardware configuracao(
            ConfiguracaoBalanca balanca, ConfiguracaoImpressao impressao, ConfiguracaoGaveta gaveta) {
        return new ConfiguracaoHardware(balanca, impressao, gaveta, ConfiguracaoTela.padrao());
    }

    private <T> T get(String caminho, TerminalDeTeste terminal, Class<T> tipo) {
        HttpResponse<String> resposta = cliente.get(caminho, terminal.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(200);
        return json.readValue(resposta.body(), tipo);
    }

    private String codigo(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class).codigo();
    }
}
