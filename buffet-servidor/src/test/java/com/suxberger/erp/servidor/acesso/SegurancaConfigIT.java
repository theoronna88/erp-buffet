package com.suxberger.erp.servidor.acesso;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.servidor.acesso.terminal.TerminalService;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
class SegurancaConfigIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    @Autowired
    private TerminalService terminais;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
    }

    @Test
    void healthEhPublico() {
        HttpResponse<String> resposta = cliente.get("/actuator/health");

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(resposta.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void semTerminalAApiRespondeNaoAutenticadoEmProblemDetails() {
        HttpResponse<String> resposta = cliente.get("/api/v1/teste/terminal");

        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(resposta.headers().firstValue("Content-Type")).hasValue("application/problem+json");
        assertThat(problema(resposta).codigo()).isEqualTo("NAO_AUTENTICADO");
        assertThat(problema(resposta).instance()).isEqualTo("/api/v1/teste/terminal");
    }

    @Test
    void terminalPareadoEhAutenticadoEIdentificado() {
        TerminalDeTeste terminal = acessos.novoTerminal();

        HttpResponse<String> resposta = cliente.get("/api/v1/teste/terminal", terminal.cabecalhos());

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(resposta.body()).contains(terminal.id().toString());
    }

    @Test
    void chaveErradaRespondeTerminalNaoAutorizado() {
        TerminalDeTeste terminal = acessos.novoTerminal();
        Map<String, String> cabecalhos = terminal.cabecalhosCom(Cabecalhos.TERMINAL_CHAVE, "outra-chave");

        HttpResponse<String> resposta = cliente.get("/api/v1/teste/terminal", cabecalhos);

        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(problema(resposta).codigo()).isEqualTo("TERMINAL_NAO_AUTORIZADO");
    }

    @Test
    void terminalInexistenteRespondeTerminalNaoAutorizado() {
        HttpResponse<String> resposta = cliente.get(
                "/api/v1/teste/terminal",
                Map.of(Cabecalhos.TERMINAL_ID, UUID.randomUUID().toString(), Cabecalhos.TERMINAL_CHAVE, "x"));

        assertThat(problema(resposta).codigo()).isEqualTo("TERMINAL_NAO_AUTORIZADO");
    }

    @Test
    void terminalRevogadoPassaASerRecusado() {
        TerminalDeTeste terminal = acessos.novoTerminal();
        terminais.revogar(terminal.id());

        HttpResponse<String> resposta = cliente.get("/api/v1/teste/terminal", terminal.cabecalhos());

        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(problema(resposta).codigo()).isEqualTo("TERMINAL_NAO_AUTORIZADO");
    }

    @Test
    void pareamentoPeloTecnicoEhPublicoMasExigeASenhaDeInstalacao() {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/instalacao/pareamento", "{\"senhaInstalacao\":\"errada\",\"nomeTerminal\":\"X\"}", Map.of());

        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(problema(resposta).codigo()).isEqualTo("SENHA_INSTALACAO_INVALIDA");
    }

    private ProblemaApi problema(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class);
    }
}
