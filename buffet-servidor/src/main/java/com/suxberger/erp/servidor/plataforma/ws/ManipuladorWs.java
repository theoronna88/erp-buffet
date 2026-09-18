package com.suxberger.erp.servidor.plataforma.ws;

import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Recebe as mensagens dos terminais. Por enquanto, só o sinal de vida: {@code PING} → {@code PONG}. */
class ManipuladorWs extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(ManipuladorWs.class);

    private final ConexoesWs conexoes;
    private final JsonMapper json;

    ManipuladorWs(ConexoesWs conexoes, JsonMapper json) {
        this.conexoes = conexoes;
        this.json = json;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession sessao) {
        conexoes.adicionar(sessao);
        log.debug("WebSocket conectado: {} ({} conexões)", sessao.getId(), conexoes.quantidade());
    }

    @Override
    protected void handleTextMessage(WebSocketSession sessao, TextMessage mensagem) {
        MensagemWs recebida;
        try {
            recebida = json.readValue(mensagem.getPayload(), MensagemWs.class);
        } catch (JacksonException e) {
            log.debug("Mensagem WebSocket inválida ignorada: {}", mensagem.getPayload());
            return;
        }
        if (TipoMensagem.PING.name().equals(recebida.tipo())) {
            conexoes.enviar(sessao, MensagemWs.de(TipoMensagem.PONG));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession sessao, CloseStatus status) {
        conexoes.remover(sessao);
        log.debug("WebSocket desconectado: {} ({})", sessao.getId(), status);
    }
}
