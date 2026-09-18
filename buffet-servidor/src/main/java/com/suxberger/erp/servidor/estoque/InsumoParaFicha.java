package com.suxberger.erp.servidor.estoque;

import com.suxberger.erp.contrato.estoque.Unidade;
import java.math.BigDecimal;
import java.util.UUID;

/** O que a produção precisa saber do insumo: unidade e custo médio atual (R$ por unidade). */
public record InsumoParaFicha(UUID id, String nome, Unidade unidade, BigDecimal custoMedio, boolean ativo) {}
