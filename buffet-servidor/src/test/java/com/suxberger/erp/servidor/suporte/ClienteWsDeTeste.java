package com.suxberger.erp.servidor.suporte;

import com.suxberger.erp.contrato.ws.MensagemWs;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.json.JsonMapper;

/** WebSocket de um terminal de teste: guarda as mensagens recebidas para as asserções. */
public class ClienteWsDeTeste implements AutoCloseable {

    private final JsonMapper json = JsonMapper.builder().build();
    private final BlockingQueue<String> recebidas = new LinkedBlockingQueue<>();
    private final WebSocket ws;

    public ClienteWsDeTeste(int porta, TerminalDeTeste terminal) throws Exception {
        WebSocket.Builder construtor =
                HttpClient.newHttpClient().newWebSocketBuilder().connectTimeout(Duration.ofSeconds(5));
        terminal.cabecalhos().forEach(construtor::header);
        ws = construtor
                .buildAsync(URI.create("ws://localhost:" + porta + "/ws"), new Ouvinte())
                .get(5, TimeUnit.SECONDS);
        // O servidor registra a sessão logo depois do handshake; espera um instante para não perder mensagens.
        Thread.sleep(100);
    }

    public WebSocket ws() {
        return ws;
    }

    /** Próxima mensagem do tipo pedido, descartando as outras; vazio se não chegar em 5 s. */
    public Optional<MensagemWs> esperar(String tipo) throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < limite) {
            String texto = recebidas.poll(100, TimeUnit.MILLISECONDS);
            if (texto != null) {
                MensagemWs mensagem = json.readValue(texto, MensagemWs.class);
                if (mensagem.tipo().equals(tipo)) {
                    return Optional.of(mensagem);
                }
            }
        }
        return Optional.empty();
    }

    /** Próxima mensagem de qualquer tipo, em até 5 s. */
    public Optional<MensagemWs> proxima() throws InterruptedException {
        return Optional.ofNullable(recebidas.poll(5, TimeUnit.SECONDS)).map(t -> json.readValue(t, MensagemWs.class));
    }

    /** Nenhuma mensagem do tipo chega no intervalo. */
    public boolean nadaDoTipo(String tipo, Duration intervalo) throws InterruptedException {
        long limite = System.nanoTime() + intervalo.toNanos();
        while (System.nanoTime() < limite) {
            String texto = recebidas.poll(50, TimeUnit.MILLISECONDS);
            if (texto != null && json.readValue(texto, MensagemWs.class).tipo().equals(tipo)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void close() {
        ws.abort();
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
