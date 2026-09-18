package com.suxberger.erp.servidor.plataforma.ws;

import com.suxberger.erp.servidor.plataforma.FonteDeAutoria;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/** Guarda na sessão WebSocket o terminal autenticado no handshake, para as notificações dirigidas a ele. */
class TerminalNoHandshake implements HandshakeInterceptor {

    private final ObjectProvider<FonteDeAutoria> autoria;

    TerminalNoHandshake(ObjectProvider<FonteDeAutoria> autoria) {
        this.autoria = autoria;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest requisicao,
            ServerHttpResponse resposta,
            WebSocketHandler manipulador,
            Map<String, Object> atributos) {
        FonteDeAutoria fonte = autoria.getIfAvailable();
        if (fonte != null) {
            fonte.atual().terminalId().ifPresent(id -> atributos.put(ConexoesWs.ATRIBUTO_TERMINAL, id));
        }
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest requisicao, ServerHttpResponse resposta, WebSocketHandler manipulador, Exception erro) {}
}
