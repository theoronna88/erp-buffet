package com.suxberger.erp.servidor.vendas.dominio;

import com.suxberger.erp.contrato.catalogo.TipoProduto;
import java.util.UUID;

/** O que a comanda precisa saber do produto no momento do lançamento. */
public record ProdutoParaLancamento(UUID id, String nome, TipoProduto tipo, Dinheiro preco, boolean ativo) {}
