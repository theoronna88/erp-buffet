package com.suxberger.erp.servidor.plataforma.ws;

import com.suxberger.erp.servidor.plataforma.FonteDeAutoria;
import org.springframework.beans.factory.ObjectProvider;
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
    private final ObjectProvider<FonteDeAutoria> autoria;

    WsConfig(ConexoesWs conexoes, JsonMapper json, ObjectProvider<FonteDeAutoria> autoria) {
        this.conexoes = conexoes;
        this.json = json;
        this.autoria = autoria;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registro) {
        // Rede local: terminais JavaFX, não navegadores; a origem não é verificada.
        // O handshake passa pela segurança HTTP: só terminais autenticados chegam aqui.
        registro.addHandler(new ManipuladorWs(conexoes, json), CAMINHO)
                .addInterceptors(new TerminalNoHandshake(autoria))
                .setAllowedOrigins("*");
    }
}
