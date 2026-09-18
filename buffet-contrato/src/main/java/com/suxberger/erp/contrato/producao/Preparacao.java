package com.suxberger.erp.contrato.producao;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Preparação do buffet (o que vai na cuba) com a ficha técnica. Custos calculados pelo custo médio atual dos insumos.
 *
 * @param rendimentoKg quanto a receita da ficha rende, em kg de preparação pronta
 * @param custoReceita soma dos insumos de uma receita
 * @param custoPorKg custo da receita ÷ rendimento (4 casas)
 */
public record Preparacao(
        UUID id,
        String nome,
        BigDecimal rendimentoKg,
        boolean ativa,
        List<ItemFicha> itens,
        BigDecimal custoReceita,
        BigDecimal custoPorKg) {}
