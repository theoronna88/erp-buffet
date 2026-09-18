package com.suxberger.erp.servidor.acesso;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.BALANCA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.SalvarOperador;
import com.suxberger.erp.contrato.acesso.Sessao;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.servidor.acesso.operador.OperadorService;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste.OperadorDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
class SessaoIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    @Autowired
    private OperadorService operadores;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
    }

    @Test
    void loginPorPinDevolveTokenEPermissoesEfetivas() {
        OperadorDeTeste operador = acessos.novoOperador(BALANCA, CAIXA);
        TerminalDeTeste terminal = acessos.novoTerminal();

        HttpResponse<String> resposta = entrar(terminal, operador.pin());

        assertThat(resposta.statusCode()).isEqualTo(201);
        Sessao sessao = json.readValue(resposta.body(), Sessao.class);
        assertThat(sessao.token()).isNotBlank();
        assertThat(sessao.operador().nome()).isEqualTo(operador.nome());
        assertThat(sessao.permissoes())
                .containsExactlyInAnyOrder(
                        Permissao.OPERAR_BALANCA,
                        Permissao.LANCAR_ITEM,
                        Permissao.FECHAR_COMANDA,
                        Permissao.OPERAR_CAIXA);
        assertThat(operadorVisto(terminal.comSessao(sessao.token())))
                .isEqualTo(operador.id().toString());
    }

    @Test
    void pinErradoEhRecusado() {
        HttpResponse<String> resposta = entrar(acessos.novoTerminal(), "000000");

        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(problema(resposta).codigo()).isEqualTo("PIN_INVALIDO");
    }

    @Test
    void cincoPinsErradosBloqueiamOLoginDoTerminalMesmoComPinCerto() {
        OperadorDeTeste operador = acessos.novoOperador(BALANCA);
        TerminalDeTeste terminal = acessos.novoTerminal();
        for (int i = 0; i < 5; i++) {
            entrar(terminal, "000000");
        }

        HttpResponse<String> resposta = entrar(terminal, operador.pin());

        assertThat(resposta.statusCode()).isEqualTo(429);
        assertThat(problema(resposta).codigo()).isEqualTo("LOGIN_BLOQUEADO");
        assertThat(entrar(acessos.novoTerminal(), operador.pin()).statusCode())
                .as("outro terminal não é afetado")
                .isEqualTo(201);
    }

    @Test
    void trocaDeOperadorEncerraASessaoAnteriorDoTerminal() {
        OperadorDeTeste ana = acessos.novoOperador(BALANCA);
        OperadorDeTeste bia = acessos.novoOperador(CAIXA);
        TerminalDeTeste comAna = acessos.logado(ana);

        TerminalDeTeste comBia = acessos.logar(comAna.semSessao(), bia);

        assertThat(operadorVisto(comAna)).isEmpty();
        assertThat(operadorVisto(comBia)).isEqualTo(bia.id().toString());
    }

    @Test
    void sairEncerraASessao() {
        TerminalDeTeste terminal = acessos.logado(acessos.novoOperador(BALANCA));

        assertThat(cliente.delete("/api/v1/sessoes/atual", terminal.cabecalhos())
                        .statusCode())
                .isEqualTo(204);
        assertThat(operadorVisto(terminal)).isEmpty();
    }

    @Test
    void tokenNaoValeEmOutroTerminal() {
        TerminalDeTeste terminal = acessos.logado(acessos.novoOperador(BALANCA));
        TerminalDeTeste outro =
                acessos.novoTerminal().comSessao(terminal.token().orElseThrow());

        assertThat(operadorVisto(outro)).isEmpty();
    }

    @Test
    void desativarOperadorEncerraAsSessoesDele() throws InterruptedException {
        OperadorDeTeste operador = acessos.novoOperador(BALANCA);
        TerminalDeTeste terminal = acessos.logado(operador);

        operadores.alterar(operador.id(), new SalvarOperador(operador.nome(), null, false, Set.of(BALANCA)));

        assertThat(operadorVisto(terminal)).isEmpty();
    }

    private HttpResponse<String> entrar(TerminalDeTeste terminal, String pin) {
        return cliente.post("/api/v1/sessoes", "{\"pin\":\"" + pin + "\"}", terminal.cabecalhos());
    }

    @SuppressWarnings("unchecked")
    private String operadorVisto(TerminalDeTeste terminal) {
        HttpResponse<String> resposta = cliente.get("/api/v1/teste/operador", terminal.cabecalhos());
        return (String) json.readValue(resposta.body(), Map.class).getOrDefault("operadorId", "");
    }

    private ProblemaApi problema(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class);
    }
}
