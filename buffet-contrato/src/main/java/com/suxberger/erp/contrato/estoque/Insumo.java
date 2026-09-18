package com.suxberger.erp.contrato.estoque;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Insumo com saldo e custo médio ponderado (R$ por unidade).
 *
 * @param saldo pode ser negativo: produção lançada antes da entrada da mercadoria
 */
public record Insumo(
        UUID id,
        String nome,
        Unidade unidade,
        BigDecimal estoqueMinimo,
        BigDecimal saldo,
        BigDecimal custoMedio,
        boolean ativo) {

    public boolean abaixoDoMinimo() {
        return saldo.compareTo(estoqueMinimo) < 0;
    }

    /** Valor do saldo ao custo médio (zero se o saldo for negativo). */
    public BigDecimal valorEmEstoque() {
        return saldo.signum() <= 0
                ? BigDecimal.ZERO.setScale(2)
                : saldo.multiply(custoMedio).setScale(2, java.math.RoundingMode.HALF_UP);
    }
}
