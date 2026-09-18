package com.suxberger.erp.terminal.sessao;

import com.suxberger.erp.contrato.acesso.Login;
import com.suxberger.erp.contrato.acesso.Sessao;
import com.suxberger.erp.terminal.api.ClienteApi;

public class ServicoDeSessaoHttp implements ServicoDeSessao {

    private final ClienteApi api;

    public ServicoDeSessaoHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public Sessao entrar(String pin) {
        return api.post("/api/v1/sessoes", new Login(pin), Sessao.class);
    }

    @Override
    public Sessao atual() {
        return api.get("/api/v1/sessoes/atual", Sessao.class);
    }

    @Override
    public void sair() {
        api.delete("/api/v1/sessoes/atual");
    }
}
