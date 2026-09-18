package com.suxberger.erp.terminal.telas.cadastros;

import com.suxberger.erp.contrato.catalogo.Categoria;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.SalvarCategoria;
import com.suxberger.erp.contrato.catalogo.SalvarProduto;
import com.suxberger.erp.terminal.api.ClienteApi;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.type.TypeReference;

public class ServicoDeCadastrosHttp implements ServicoDeCadastros {

    private final ClienteApi api;

    public ServicoDeCadastrosHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public List<Categoria> categorias() {
        return api.get("/api/v1/categorias", new TypeReference<List<Categoria>>() {});
    }

    @Override
    public Categoria salvarCategoria(Optional<UUID> id, SalvarCategoria dados) {
        return id.map(i -> api.put("/api/v1/categorias/" + i, dados, Categoria.class))
                .orElseGet(() -> api.post("/api/v1/categorias", dados, Categoria.class));
    }

    @Override
    public List<Produto> produtos() {
        return api.get("/api/v1/produtos", new TypeReference<List<Produto>>() {});
    }

    @Override
    public Produto salvarProduto(Optional<UUID> id, SalvarProduto dados) {
        return id.map(i -> api.put("/api/v1/produtos/" + i, dados, Produto.class))
                .orElseGet(() -> api.post("/api/v1/produtos", dados, Produto.class));
    }
}
