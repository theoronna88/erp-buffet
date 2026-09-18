package com.suxberger.erp.terminal.api;

import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Conexão WebSocket com o servidor. Entrega as notificações ao {@link Ouvinte} e funciona como sinal de vida:
 * envia {@code PING} periodicamente e, se o {@code PONG} não voltar a tempo, derruba a conexão e avisa
 * {@link Ouvinte#desconectado} (cobre cabo desligado, quando o sistema operacional não percebe a queda).
 */
public class ClienteWs {

    /** Callbacks chamados fora da thread do JavaFX. */
    public interface Ouvinte {
        void mensagem(MensagemWs mensagem);

        void desconectado(Throwable causa);
    }

    static final Duration INTERVALO_PING = Duration.ofMillis(1500);
    static final Duration LIMITE_SEM_PONG = Duration.ofSeconds(4);
    private static final Duration TIMEOUT_CONEXAO = Duration.ofSeconds(3);
    private static final Logger log = LoggerFactory.getLogger(ClienteWs.class);

    private final URI endereco;
    private final JsonMapper json;
    private final Supplier<Map<String, String>> cabecalhosDeAutenticacao;
    private final Ouvinte ouvinte;
    private final ScheduledExecutorService relogio = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "ws-sinal-de-vida");
        thread.setDaemon(true);
        return thread;
    });

    private volatile WebSocket ws;
    private volatile Instant ultimoPong = Instant.now();
    private volatile ScheduledFuture<?> ping;
    private final AtomicBoolean avisouQueda = new AtomicBoolean();

    public ClienteWs(
            URI endereco, JsonMapper json, Supplier<Map<String, String>> cabecalhosDeAutenticacao, Ouvinte ouvinte) {
        this.endereco = endereco;
        this.json = json;
        this.cabecalhosDeAutenticacao = cabecalhosDeAutenticacao;
        this.ouvinte = ouvinte;
    }

    /** Conecta e bloqueia até conseguir ou falhar. */
    public void conectar() {
        desconectar();
        WebSocket.Builder construtor =
                HttpClient.newHttpClient().newWebSocketBuilder().connectTimeout(TIMEOUT_CONEXAO);
        cabecalhosDeAutenticacao.get().forEach(construtor::header);
        try {
            ws = construtor
                    .buildAsync(endereco, new Recepcao())
                    .get(TIMEOUT_CONEXAO.toMillis() + 500, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServidorIndisponivelException("Conexão WebSocket interrompida", e);
        } catch (Exception e) {
            throw new ServidorIndisponivelException("WebSocket não conectou: " + endereco, e);
        }
        ultimoPong = Instant.now();
        avisouQueda.set(false);
        ping = relogio.scheduleAtFixedRate(
                this::verificarSinalDeVida, 0, INTERVALO_PING.toMillis(), TimeUnit.MILLISECONDS);
    }

    public void desconectar() {
        if (ping != null) {
            ping.cancel(false);
        }
        WebSocket atual = ws;
        ws = null;
        if (atual != null) {
            atual.abort();
        }
    }

    private void verificarSinalDeVida() {
        WebSocket atual = ws;
        if (atual == null) {
            return;
        }
        if (Duration.between(ultimoPong, Instant.now()).compareTo(LIMITE_SEM_PONG) > 0) {
            cair(new IllegalStateException("Servidor não respondeu ao PING em " + LIMITE_SEM_PONG.toSeconds() + " s"));
            return;
        }
        atual.sendText(json.writeValueAsString(MensagemWs.de(TipoMensagem.PING)), true)
                .exceptionally(erro -> {
                    cair(erro);
                    return null;
                });
    }

    private void cair(Throwable causa) {
        if (avisouQueda.compareAndSet(false, true)) {
            log.warn("Conexão WebSocket perdida: {}", causa.toString());
            desconectar();
            ouvinte.desconectado(causa);
        }
    }

    private class Recepcao implements WebSocket.Listener {

        private final StringBuilder parcial = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence dados, boolean ultima) {
            parcial.append(dados);
            if (ultima) {
                String texto = parcial.toString();
                parcial.setLength(0);
                receber(texto);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int status, String motivo) {
            if (webSocket == ws) {
                cair(new IllegalStateException("Servidor fechou o WebSocket: " + status + " " + motivo));
            }
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable erro) {
            if (webSocket == ws) {
                cair(erro);
            }
        }
    }

    private void receber(String texto) {
        MensagemWs mensagem;
        try {
            mensagem = json.readValue(texto, MensagemWs.class);
        } catch (JacksonException e) {
            log.debug("Mensagem WebSocket inválida ignorada: {}", texto);
            return;
        }
        if (TipoMensagem.PONG.name().equals(mensagem.tipo())) {
            ultimoPong = Instant.now();
            return;
        }
        ouvinte.mensagem(mensagem);
    }
}
