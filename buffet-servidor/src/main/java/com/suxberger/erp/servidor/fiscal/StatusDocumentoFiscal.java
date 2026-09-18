package com.suxberger.erp.servidor.fiscal;

public enum StatusDocumentoFiscal {
    /** Emissor desativado: a venda foi registrada, sem documento fiscal. */
    NAO_EMITIDO,
    /** Aguardando emissão (inclusive depois de uma falha: a venda nunca é desfeita). */
    PENDENTE,
    AUTORIZADO,
    REJEITADO,
    EM_CONTINGENCIA,
    CANCELADO
}
