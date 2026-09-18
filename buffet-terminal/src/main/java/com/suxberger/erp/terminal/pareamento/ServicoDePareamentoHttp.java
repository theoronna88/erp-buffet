package com.suxberger.erp.terminal.pareamento;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.UsoDePareamento;
import com.suxberger.erp.terminal.api.ClienteApi;
import com.suxberger.erp.terminal.api.ObservadorDeConexao;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

public class ServicoDePareamentoHttp implements ServicoDePareamento {

    private final JsonMapper json;

    public ServicoDePareamentoHttp(JsonMapper json) {
        this.json = json;
    }

    @Override
    public CredenciaisTerminal usar(URI servidor, String codigo, String versaoApp) {
        ClienteApi api = new ClienteApi(servidor, json, Map::of, ObservadorDeConexao.NENHUM);
        String caminho = "/api/v1/pareamentos/" + URLEncoder.encode(codigo.strip(), StandardCharsets.UTF_8) + "/uso";
        return api.post(caminho, new UsoDePareamento(versaoApp), CredenciaisTerminal.class);
    }
}
