package com.suxberger.erp.servidor.plataforma.ws;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import com.suxberger.erp.servidor.TestcontainersConfiguration;
import com.suxberger.erp.servidor.plataforma.NotificadorTerminais;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.json.JsonMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSocketIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private NotificadorTerminais notificador;

    @Autowired
    private ConexoesWs conexoes;

    private final JsonMapper json = JsonMapper.builder().build();
    private final BlockingQueue<String> recebidas = new LinkedBlockingQueue<>();
    private WebSocket ws;

    @BeforeEach
    void conectar() throws Exception {
        int antes = conexoes.quantidade();
        ws = HttpClient.newHttpClient()
                .newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(5))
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
