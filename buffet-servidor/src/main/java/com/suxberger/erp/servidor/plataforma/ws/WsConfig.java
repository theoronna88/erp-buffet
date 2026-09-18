package com.suxberger.erp.servidor.plataforma.ws;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import tools.jackson.databind.json.JsonMapper;

/** WebSocket simples (sem STOMP) em {@code /ws} (seção 5.3 do plano). */
@Configuration(proxyBeanMethods = false)
@EnableWebSocket
class WsConfig implements WebSocketConfigurer {

    static final String CAMINHO = "/ws";

    private final ConexoesWs conexoes;
    private final JsonMapper json;

    WsConfig(ConexoesWs conexoes, JsonMapper json) {
        this.conexoes = conexoes;
        this.json = json;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registro) {
        // Rede local: terminais JavaFX, não navegadores; a origem não é verificada.
        registro.addHandler(new ManipuladorWs(conexoes, json), CAMINHO).setAllowedOrigins("*");
    }
}
