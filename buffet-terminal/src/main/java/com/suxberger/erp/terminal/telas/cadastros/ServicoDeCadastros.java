package com.suxberger.erp.terminal.telas.cadastros;

import com.suxberger.erp.contrato.catalogo.Categoria;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.SalvarCategoria;
import com.suxberger.erp.contrato.catalogo.SalvarProduto;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Catálogo (bloqueante: fora da thread do JavaFX). */
public interface ServicoDeCadastros {

    List<Categoria> categorias();

    Categoria salvarCategoria(Optional<UUID> id, SalvarCategoria dados);

    /** Todos os produtos, ativos e inativos. */
    List<Produto> produtos();

    Produto salvarProduto(Optional<UUID> id, SalvarProduto dados);
}
