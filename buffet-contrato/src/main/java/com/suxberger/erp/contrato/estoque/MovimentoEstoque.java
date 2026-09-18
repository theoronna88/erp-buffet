package com.suxberger.erp.contrato.estoque;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Linha do extrato do insumo.
 *
 * @param quantidade positiva entra, negativa sai
 * @param valor em R$, com o mesmo sinal da quantidade
 */
public record MovimentoEstoque(
        UUID id,
        TipoMovimentoEstoque tipo,
        BigDecimal quantidade,
        BigDecimal valor,
        BigDecimal saldoApos,
        BigDecimal custoMedioApos,
        String descricao,
        String operador,
        Instant registradoEm) {}
