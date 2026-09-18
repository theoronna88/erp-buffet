package com.suxberger.erp.terminal.telas.producao;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.terminal.api.ClienteApi;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.type.TypeReference;

public class ServicoDeProducaoHttp implements ServicoDeProducao {

    private final ClienteApi api;

    public ServicoDeProducaoHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public List<Preparacao> preparacoes() {
        return api.get("/api/v1/producao/preparacoes", new TypeReference<List<Preparacao>>() {});
    }

    @Override
    public Preparacao salvarPreparacao(Optional<UUID> id, SalvarPreparacao dados) {
        return id.map(i -> api.put("/api/v1/producao/preparacoes/" + i, dados, Preparacao.class))
                .orElseGet(() -> api.post("/api/v1/producao/preparacoes", dados, Preparacao.class));
    }

    @Override
    public List<Insumo> insumos() {
        return api.get("/api/v1/estoque/insumos", new TypeReference<List<Insumo>>() {});
    }
}
