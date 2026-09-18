package com.suxberger.erp.contrato.producao;

import com.suxberger.erp.contrato.estoque.Unidade;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Insumo da ficha técnica, com o custo pelo custo médio atual.
 *
 * @param quantidade na unidade do insumo, para uma receita (que rende {@link Preparacao#rendimentoKg()})
 */
public record ItemFicha(
        UUID insumoId,
        String insumo,
        Unidade unidade,
        BigDecimal quantidade,
        BigDecimal custoMedio,
        BigDecimal custo) {}
