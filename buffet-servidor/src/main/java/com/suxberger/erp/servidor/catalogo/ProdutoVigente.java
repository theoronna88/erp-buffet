package com.suxberger.erp.servidor.catalogo;

import com.suxberger.erp.contrato.catalogo.TipoProduto;
import java.math.BigDecimal;
import java.util.UUID;

/** Produto como está agora: {@code preco} por quilo ou por unidade, conforme o tipo. */
public record ProdutoVigente(UUID id, String nome, TipoProduto tipo, BigDecimal preco, boolean ativo) {}
