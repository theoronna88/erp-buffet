package com.suxberger.erp.servidor.acesso;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.SUPORTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.contrato.hardware.ResultadoTesteHardware;
import com.suxberger.erp.contrato.hardware.SolicitarTesteHardware;
import com.suxberger.erp.contrato.hardware.StatusTesteHardware;
import com.suxberger.erp.contrato.hardware.TesteHardware;
import com.suxberger.erp.contrato.hardware.TipoTesteHardware;
import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.contrato.ws.TesteHardwareSolicitado;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.ClienteWsDeTeste;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

/** O técnico pede o teste de outra máquina; o terminal alvo executa e devolve. */
@TesteDeIntegracao
class TestesDeHardwareIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;
    private TerminalDeTeste tecnico;
    private TerminalDeTeste caixa;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        tecnico = acessos.logado(acessos.novoOperador(SUPORTE));
        caixa = acessos.novoTerminal();
    }

    @Test
    void terminalRecebeOPedidoExecutaEDevolveOResultado() throws Exception {
        try (ClienteWsDeTeste ws = new ClienteWsDeTeste(porta, caixa)) {
            TesteHardware pedido = solicitar(TipoTesteHardware.ABRIR_GAVETA);
            assertThat(pedido.status()).isEqualTo(StatusTesteHardware.SOLICITADO);

            MensagemWs mensagem = ws.esperar("TESTE_HARDWARE_SOLICITADO").orElseThrow();
            TesteHardwareSolicitado recebido = json.convertValue(mensagem.dados(), TesteHardwareSolicitado.class);
            assertThat(recebido.testeId()).isEqualTo(pedido.id());
            assertThat(recebido.tipo()).isEqualTo(TipoTesteHardware.ABRIR_GAVETA);

            HttpResponse<String> resposta = responder(caixa, pedido, new ResultadoTesteHardware(true, "Gaveta aberta"));
            assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(204);
            responder(caixa, pedido, new ResultadoTesteHardware(false, "reenvio atrasado"));

            TesteHardware concluido = consultar(pedido);
            assertThat(concluido.status()).isEqualTo(StatusTesteHardware.OK);
            assertThat(concluido.resultado()).isEqualTo("Gaveta aberta");
            assertThat(concluido.concluidoEm()).isNotNull();
        }
    }

    @Test
    void outroTerminalNaoRespondePorEle() {
        TesteHardware pedido = solicitar(TipoTesteHardware.LER_BALANCA);

        HttpResponse<String> resposta =
                responder(acessos.novoTerminal(), pedido, new ResultadoTesteHardware(true, "0,520 kg"));

        assertThat(resposta.statusCode()).isEqualTo(404);
        assertThat(consultar(pedido).status()).isEqualTo(StatusTesteHardware.SOLICITADO);
    }

    @Test
    void soOTecnicoPedeTestes() {
        TerminalDeTeste gerente = acessos.logado(acessos.novoOperador(GERENTE));

        HttpResponse<String> resposta = cliente.post(
                "/api/v1/terminais/" + caixa.id() + "/testes",
                json.writeValueAsString(new SolicitarTesteHardware(TipoTesteHardware.IMPRIMIR_TESTE)),
                gerente.cabecalhos());

        assertThat(json.readValue(resposta.body(), ProblemaApi.class).codigo()).isEqualTo("SEM_PERMISSAO");
    }

    private TesteHardware solicitar(TipoTesteHardware tipo) {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/terminais/" + caixa.id() + "/testes",
                json.writeValueAsString(new SolicitarTesteHardware(tipo)),
                tecnico.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), TesteHardware.class);
    }

    private HttpResponse<String> responder(
            TerminalDeTeste terminal, TesteHardware teste, ResultadoTesteHardware resultado) {
        return cliente.put(
                "/api/v1/terminais/eu/testes/" + teste.id(), json.writeValueAsString(resultado), terminal.cabecalhos());
    }

    private TesteHardware consultar(TesteHardware teste) {
        return json.readValue(
                cliente.get("/api/v1/terminais/" + caixa.id() + "/testes/" + teste.id(), tecnico.cabecalhos())
                        .body(),
                TesteHardware.class);
    }
}
