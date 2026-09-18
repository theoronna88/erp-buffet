package com.suxberger.erp.contrato.financeiro;

/** O que o gerente decidiu sobre um caixa que não bateu. */
public enum DecisaoFechamentoCaixa {
    /** Aceita a contagem do operador, com a diferença, e justifica. */
    APROVADO,
    /** Não aprova: dá o parecer e corrige a contagem com os valores certos. */
    CORRIGIDO
}
