package com.suxberger.erp.contrato.estoque;

public enum TipoMovimentoEstoque {
    ENTRADA,
    /** Baixa pela ficha técnica ao lançar produção. */
    PRODUCAO,
    /** Diferença do inventário. */
    AJUSTE
}
