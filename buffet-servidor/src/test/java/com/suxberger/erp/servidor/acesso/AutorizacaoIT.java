package com.suxberger.erp.servidor.acesso;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.BALANCA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste.OperadorDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
class AutorizacaoIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
    }

    @Test
    void endpointComumExigeOperadorLogado() {
        HttpResponse<String> resposta =
                cliente.get("/api/v1/teste/operador", acessos.novoTerminal().cabecalhos());

        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(problema(resposta).codigo()).isEqualTo("SESSAO_NECESSARIA");
    }

    @Test
    void semAPermissaoARequisicaoDiretaEhRecusadaMesmoComATelaOculta() {
        TerminalDeTeste balanca = acessos.logado(acessos.novoOperador(BALANCA));

        HttpResponse<String> resposta = cliente.get("/api/v1/operadores", balanca.cabecalhos());

        assertThat(resposta.statusCode()).isEqualTo(403);
        assertThat(problema(resposta).codigo()).isEqualTo("SEM_PERMISSAO");
    }

    @Test
    void comAPermissaoARequisicaoPassa() {
        TerminalDeTeste gerente = acessos.logado(acessos.novoOperador(GERENTE));

        assertThat(cliente.get("/api/v1/operadores", gerente.cabecalhos()).statusCode())
                .isEqualTo(200);
    }

    @Test
    void acaoRestritaSemPermissaoESemAutorizadorEhRecusada() {
        TerminalDeTeste caixa = acessos.logado(acessos.novoOperador(CAIXA));

        HttpResponse<String> resposta = cliente.post("/api/v1/teste/restrito", "{}", caixa.cabecalhos());

        assertThat(problema(resposta).codigo()).isEqualTo("SEM_PERMISSAO");
    }

    @Test
    void pinDoGerenteAutorizaAAcaoERegistraQuemAutorizou() {
        OperadorDeTeste caixa = acessos.novoOperador(CAIXA);
        OperadorDeTeste gerente = acessos.novoOperador(GERENTE);
        TerminalDeTeste terminal = acessos.logado(caixa);

        HttpResponse<String> resposta = cliente.post(
                "/api/v1/teste/restrito", "{}", terminal.cabecalhosCom(Cabecalhos.AUTORIZADOR_PIN, gerente.pin()));

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(corpo(resposta))
                .containsEntry("operadorId", caixa.id().toString())
                .containsEntry("autorizadorId", gerente.id().toString());
    }

    @Test
    void pinDeQuemNaoTemAPermissaoNaoAutoriza() {
        OperadorDeTeste outroCaixa = acessos.novoOperador(CAIXA);
        TerminalDeTeste terminal = acessos.logado(acessos.novoOperador(CAIXA));

        HttpResponse<String> resposta = cliente.post(
                "/api/v1/teste/restrito", "{}", terminal.cabecalhosCom(Cabecalhos.AUTORIZADOR_PIN, outroCaixa.pin()));

        assertThat(resposta.statusCode()).isEqualTo(403);
        assertThat(problema(resposta).codigo()).isEqualTo("AUTORIZACAO_NEGADA");
    }

    @Test
    void quemTemAPermissaoNaoPrecisaDeAutorizador() {
        OperadorDeTeste gerente = acessos.novoOperador(GERENTE);

        HttpResponse<String> resposta = cliente.post(
                "/api/v1/teste/restrito", "{}", acessos.logado(gerente).cabecalhos());

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(corpo(resposta)).containsEntry("autorizadorId", "");
    }

    @Test
    void mesmoTerminalLoginsDiferentesPermissoesDiferentes() {
        TerminalDeTeste terminal = acessos.novoTerminal();
        TerminalDeTeste comBalanca = acessos.logar(terminal, acessos.novoOperador(BALANCA));
        assertThat(cliente.get("/api/v1/papeis", comBalanca.cabecalhos()).statusCode())
                .isEqualTo(403);

        TerminalDeTeste comGerente = acessos.logar(terminal.semSessao(), acessos.novoOperador(GERENTE));
        assertThat(cliente.get("/api/v1/papeis", comGerente.cabecalhos()).statusCode())
                .isEqualTo(200);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> corpo(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), Map.class);
    }

    private ProblemaApi problema(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class);
    }
}
