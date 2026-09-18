package com.suxberger.erp.terminal.config;

import java.net.URI;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

/**
 * Configuração local mínima do terminal (seção 11.6 do plano): só o endereço do servidor e a identidade do terminal.
 * Todo o resto vem do servidor.
 *
 * @param arquivo de onde a configuração foi lida (e para onde o pareamento a grava)
 * @param identidade vazia antes do pareamento
 */
public record ConfiguracaoTerminal(Path arquivo, URI servidor, Optional<Identidade> identidade) {

    public record Identidade(UUID terminalId, String chave) {}

    /** Endereço do WebSocket do servidor ({@code ws://host:porta/ws}). */
    public URI enderecoWebSocket() {
        String esquema = servidor.getScheme().equals("https") ? "wss" : "ws";
        return URI.create(esquema + "://" + servidor.getAuthority() + "/ws");
    }
}
