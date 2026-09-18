package com.suxberger.erp.terminal.telas.operadores;

import com.suxberger.erp.contrato.acesso.Operador;
import com.suxberger.erp.contrato.acesso.Papel;
import com.suxberger.erp.contrato.acesso.SalvarOperador;
import com.suxberger.erp.contrato.acesso.SalvarPapel;
import com.suxberger.erp.terminal.api.ClienteApi;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.type.TypeReference;

public class ServicoDeOperadoresHttp implements ServicoDeOperadores {

    private final ClienteApi api;

    public ServicoDeOperadoresHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public List<Operador> operadores() {
        return api.get("/api/v1/operadores", new TypeReference<List<Operador>>() {});
    }

    @Override
    public Operador salvarOperador(Optional<UUID> id, SalvarOperador dados) {
        return id.map(i -> api.put("/api/v1/operadores/" + i, dados, Operador.class))
                .orElseGet(() -> api.post("/api/v1/operadores", dados, Operador.class));
    }

    @Override
    public List<Papel> papeis() {
        return api.get("/api/v1/papeis", new TypeReference<List<Papel>>() {});
    }

    @Override
    public Papel salvarPapel(Optional<UUID> id, SalvarPapel dados) {
        return id.map(i -> api.put("/api/v1/papeis/" + i, dados, Papel.class))
                .orElseGet(() -> api.post("/api/v1/papeis", dados, Papel.class));
    }

    @Override
    public void excluirPapel(UUID id) {
        api.delete("/api/v1/papeis/" + id);
    }
}
