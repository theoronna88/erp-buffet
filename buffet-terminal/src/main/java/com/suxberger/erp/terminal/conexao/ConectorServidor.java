package com.suxberger.erp.terminal.conexao;

import com.suxberger.erp.terminal.api.ClienteApi;
import com.suxberger.erp.terminal.api.ClienteWs;
import com.suxberger.erp.terminal.api.ServidorIndisponivelException;

/** Conecta ao servidor: confere o {@code /actuator/health} e abre o WebSocket. */
public class ConectorServidor implements Conector {

    private final ClienteApi api;
    private final ClienteWs ws;

    public ConectorServidor(ClienteApi api, ClienteWs ws) {
        this.api = api;
        this.ws = ws;
    }

    @Override
    public void conectar() {
        if (!api.saudavel()) {
            throw new ServidorIndisponivelException("Servidor respondeu, mas não está saudável", null);
        }
        ws.conectar();
    }

    @Override
    public void desconectar() {
        ws.desconectar();
    }
}
