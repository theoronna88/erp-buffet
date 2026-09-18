package com.suxberger.erp.contrato.financeiro;

public enum StatusSessaoCaixa {
    ABERTA,
    /** O caixa não bateu: contagem e justificativa registradas, esperando o gerente aprovar ou corrigir. */
    AGUARDANDO_APROVACAO,
    FECHADA
}
