package com.suxberger.erp.servidor.plataforma.ws;

import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import com.suxberger.erp.servidor.plataforma.NotificadorTerminais;
import java.io.IOException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import tools.jackson.databind.json.JsonMapper;

/** Conexões WebSocket abertas e envio de mensagens a elas. */
@Component
class ConexoesWs implements NotificadorTerminais {

    /** Atributo da sessão WebSocket com o {@code UUID} do terminal, preenchido na autenticação do handshake. */
    static final String ATRIBUTO_TERMINAL = "terminalId";

    private static final Logger log = LoggerFactory.getLogger(ConexoesWs.class);
    private static final int LIMITE_TEMPO_ENVIO_MS = 5_000;
    private static final int LIMITE_BUFFER_BYTES = 512 * 1024;

    private final Set<WebSocketSession> sessoes = ConcurrentHashMap.newKeySet();
    private final JsonMapper json;

    ConexoesWs(JsonMapper json) {
        this.json = json;
    }

    WebSocketSession adicionar(WebSocketSession sessao) {
        WebSocketSession segura =
                new ConcurrentWebSocketSessionDecorator(sessao, LIMITE_TEMPO_ENVIO_MS, LIMITE_BUFFER_BYTES);
        sessoes.add(segura);
        return segura;
    }

    void remover(WebSocketSession sessao) {
        sessoes.removeIf(s -> s.getId().equals(sessao.getId()));
    }

    int quantidade() {
        return sessoes.size();
    }

    void enviar(WebSocketSession sessao, MensagemWs mensagem) {
        sessoes.stream()
                .filter(s -> s.getId().equals(sessao.getId()))
                .findFirst()
                .ifPresent(s -> enviarTexto(s, json.writeValueAsString(mensagem)));
    }

    @Override
    public void enviarParaTodos(TipoMensagem tipo, Object dados) {
        String texto = json.writeValueAsString(MensagemWs.de(tipo, dados));
        sessoes.forEach(s -> enviarTexto(s, texto));
    }

    @Override
    public void enviarPara(UUID terminalId, TipoMensagem tipo, Object dados) {
        String texto = json.writeValueAsString(MensagemWs.de(tipo, dados));
        sessoes.stream()
                .filter(s -> terminalDa(s).filter(terminalId::equals).isPresent())
                .forEach(s -> enviarTexto(s, texto));
    }

    @Override
    public void desconectar(UUID terminalId) {
        sessoes.stream()
                .filter(s -> terminalDa(s).filter(terminalId::equals).isPresent())
                .forEach(s -> {
                    remover(s);
                    try {
                        s.close(CloseStatus.POLICY_VIOLATION.withReason("Terminal revogado"));
                    } catch (IOException e) {
                        log.debug("Falha ao fechar WebSocket {}", s.getId(), e);
                    }
                });
    }

    private static Optional<UUID> terminalDa(WebSocketSession sessao) {
        return Optional.ofNullable((UUID) sessao.getAttributes().get(ATRIBUTO_TERMINAL));
    }

    private void enviarTexto(WebSocketSession sessao, String texto) {
        if (!sessao.isOpen()) {
            remover(sessao);
            return;
        }
        try {
            sessao.sendMessage(new TextMessage(texto));
        } catch (IOException | RuntimeException e) {
            // Terminal lento ou caído: fecha; ele reconecta e recarrega o estado por REST.
            log.warn("Falha ao enviar mensagem ao WebSocket {}; fechando conexão", sessao.getId(), e);
            remover(sessao);
            try {
                sessao.close();
            } catch (IOException ignorada) {
                // já estava fechando
            }
        }
    }
}
