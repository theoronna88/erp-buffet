package com.suxberger.erp.terminal.telas.estoque;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.estoque.MovimentoEstoque;
import com.suxberger.erp.contrato.estoque.RegistrarEntrada;
import com.suxberger.erp.contrato.estoque.RegistrarInventario;
import com.suxberger.erp.contrato.estoque.SalvarInsumo;
import com.suxberger.erp.terminal.api.ClienteApi;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.type.TypeReference;

public class ServicoDeEstoqueHttp implements ServicoDeEstoque {

    private final ClienteApi api;

    public ServicoDeEstoqueHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public List<Insumo> insumos() {
        return api.get("/api/v1/estoque/insumos", new TypeReference<List<Insumo>>() {});
    }

    @Override
    public Insumo salvarInsumo(Optional<UUID> id, SalvarInsumo dados) {
        return id.map(i -> api.put("/api/v1/estoque/insumos/" + i, dados, Insumo.class))
                .orElseGet(() -> api.post("/api/v1/estoque/insumos", dados, Insumo.class));
    }

    @Override
    public Insumo entrada(RegistrarEntrada entrada, UUID chave) {
        return api.post("/api/v1/estoque/entradas", entrada, Insumo.class, chave);
    }

    @Override
    public Insumo inventario(RegistrarInventario contagem, UUID chave) {
        return api.post("/api/v1/estoque/inventarios", contagem, Insumo.class, chave);
    }

    @Override
    public List<MovimentoEstoque> movimentos(UUID insumo) {
        return api.get(
                "/api/v1/estoque/insumos/" + insumo + "/movimentos", new TypeReference<List<MovimentoEstoque>>() {});
    }
}
