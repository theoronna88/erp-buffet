package com.suxberger.erp.terminal.pareamento;

import com.suxberger.erp.contrato.acesso.AcessoDeInstalacao;
import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.ParearTerminal;
import com.suxberger.erp.contrato.acesso.TerminalCadastrado;
import com.suxberger.erp.terminal.api.ClienteApi;
import com.suxberger.erp.terminal.api.ObservadorDeConexao;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

public class ServicoDePareamentoHttp implements ServicoDePareamento {

    private final JsonMapper json;

    public ServicoDePareamentoHttp(JsonMapper json) {
        this.json = json;
    }

    @Override
    public List<TerminalCadastrado> terminais(URI servidor, String senhaInstalacao) {
        return Arrays.asList(cliente(servidor)
                .post(
                        "/api/v1/instalacao/terminais",
                        new AcessoDeInstalacao(senhaInstalacao),
                        TerminalCadastrado[].class));
    }

    @Override
    public CredenciaisTerminal parear(URI servidor, ParearTerminal pedido) {
        return cliente(servidor).post("/api/v1/instalacao/pareamento", pedido, CredenciaisTerminal.class);
    }

    private ClienteApi cliente(URI servidor) {
        return new ClienteApi(servidor, json, Map::of, ObservadorDeConexao.NENHUM);
    }
}
