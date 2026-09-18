package com.suxberger.erp.contrato.estoque;

public enum TipoMovimentoEstoque {
    ENTRADA,
    /** Baixa pela ficha técnica ao lançar produção. */
    PRODUCAO,
    /** Devolução da baixa de um lançamento de produção cancelado. */
    ESTORNO_PRODUCAO,
    /** Diferença do inventário. */
    AJUSTE
}
