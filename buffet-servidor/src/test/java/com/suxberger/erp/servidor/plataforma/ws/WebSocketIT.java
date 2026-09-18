package com.suxberger.erp.servidor.plataforma.ws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import com.suxberger.erp.servidor.acesso.terminal.TerminalService;
import com.suxberger.erp.servidor.plataforma.NotificadorTerminais;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
class WebSocketIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private NotificadorTerminais notificador;

    @Autowired
    private ConexoesWs conexoes;

    @Autowired
    private AcessosDeTeste acessos;

    @Autowired
    private TerminalService terminais;

    private TerminalDeTeste terminal;

    private final JsonMapper json = JsonMapper.builder().build();
    private final BlockingQueue<String> recebidas = new LinkedBlockingQueue<>();
    private WebSocket ws;

    @BeforeEach
    void conectar() throws Exception {
        terminal = acessos.novoTerminal();
        int antes = conexoes.quantidade();
        WebSocket.Builder construtor =
                HttpClient.newHttpClient().newWebSocketBuilder().connectTimeout(Duration.ofSeconds(5));
        terminal.cabecalhos().forEach(construtor::header);
        ws = construtor
                .buildAsync(URI.create("ws://localhost:" + porta + "/ws"), new Ouvinte())
                .get(5, TimeUnit.SECONDS);
        aguardar(() -> conexoes.quantidade() > antes);
    }

    @AfterEach
    void desconectar() {
        ws.sendClose(WebSocket.NORMAL_CLOSURE, "fim").join();
    }

    @Test
    void respondePingComPong() throws Exception {
        ws.sendText(json.writeValueAsString(MensagemWs.de(TipoMensagem.PING)), true)
                .join();

        assertThat(proxima().tipo()).isEqualTo("PONG");
    }

    @Test
    void notificacaoChegaATodosOsTerminaisNoEnvelopePadrao() throws Exception {
        notificador.enviarParaTodos(TipoMensagem.COMANDA_ALTERADA, Map.of("numero", 42));

        MensagemWs mensagem = proxima();
        assertThat(mensagem.tipo()).isEqualTo("COMANDA_ALTERADA");
        assertThat(mensagem.dados()).isEqualTo(Map.of("numero", 42));
    }

    @Test
    void notificacaoDirigidaChegaSoAoTerminalDoHandshake() throws Exception {
        notificador.enviarPara(UUID.randomUUID(), TipoMensagem.CATALOGO_ALTERADO, null);
        notificador.enviarPara(terminal.id(), TipoMensagem.CONFIG_TERMINAL_ALTERADA, Map.of("terminalId", "x"));

        assertThat(proxima().tipo()).isEqualTo("CONFIG_TERMINAL_ALTERADA");
    }

    @Test
    void revogarOTerminalFechaAConexaoDele() throws Exception {
        CompletableFuture<Integer> fechamento = new CompletableFuture<>();
        TerminalDeTeste outro = acessos.novoTerminal();
        WebSocket.Builder construtor = HttpClient.newHttpClient().newWebSocketBuilder();
        outro.cabecalhos().forEach(construtor::header);
        construtor
                .buildAsync(URI.create("ws://localhost:" + porta + "/ws"), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int status, String motivo) {
                        fechamento.complete(status);
                        return null;
                    }
                })
                .get(5, TimeUnit.SECONDS);
        Thread.sleep(100);

        terminais.revogar(outro.id());

        assertThat(fechamento.get(5, TimeUnit.SECONDS)).isEqualTo(1008);
    }

    @Test
    void handshakeSemTerminalEhRecusado() {
        assertThatThrownBy(() -> HttpClient.newHttpClient()
                        .newWebSocketBuilder()
                        .buildAsync(URI.create("ws://localhost:" + porta + "/ws"), new Ouvinte())
                        .get(5, TimeUnit.SECONDS))
                .rootCause()
                .hasMessageContaining("401");
    }

    @Test
    void mensagemInvalidaEhIgnoradaSemDerrubarAConexao() throws Exception {
        ws.sendText("isto não é json", true).join();
        ws.sendText(json.writeValueAsString(MensagemWs.de(TipoMensagem.PING)), true)
                .join();

        assertThat(proxima().tipo()).isEqualTo("PONG");
    }

    private MensagemWs proxima() throws InterruptedException {
        String texto = recebidas.poll(5, TimeUnit.SECONDS);
        assertThat(texto).as("mensagem recebida em até 5 s").isNotNull();
        return json.readValue(texto, MensagemWs.class);
    }

    private static void aguardar(java.util.function.BooleanSupplier condicao) throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condicao.getAsBoolean() && System.nanoTime() < limite) {
            Thread.sleep(20);
        }
        assertThat(condicao.getAsBoolean()).isTrue();
    }

    private class Ouvinte implements WebSocket.Listener {

        private final StringBuilder parcial = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence dados, boolean ultima) {
            parcial.append(dados);
            if (ultima) {
                recebidas.add(parcial.toString());
                parcial.setLength(0);
            }
            webSocket.request(1);
            return null;
        }
    }
}
