package com.suxberger.erp.terminal.conexao;

/** Estabelece e encerra a conexão com o servidor (REST + WebSocket). Chamadas bloqueantes. */
public interface Conector {

    /** @throws RuntimeException se o servidor não respondeu */
    void conectar();

    void desconectar();
}
