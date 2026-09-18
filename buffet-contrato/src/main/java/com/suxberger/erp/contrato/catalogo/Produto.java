package com.suxberger.erp.contrato.catalogo;

import java.math.BigDecimal;
import java.util.UUID;

/** @param preco por quilo ({@code POR_QUILO}) ou por unidade ({@code UNITARIO}), com 2 casas */
public record Produto(
        UUID id,
        String nome,
        UUID categoriaId,
        TipoProduto tipo,
        BigDecimal preco,
        String codigoBarras,
        boolean ativo) {}
