package com.suxberger.erp.contrato.vendas;

/** Documento fiscal pedido no fechamento (só gravado até a fase fiscal). */
public enum TipoDocumentoFiscal {
    /** NFC-e (modelo 65), impressa na térmica. Padrão. */
    CUPOM,
    /** NF-e (modelo 55) com DANFE em A4. */
    NOTA_GRANDE
}
