package com.suxberger.erp.hardware.impressao;

/** Impressora A4 (DANFE da nota grande, relatórios). */
public interface ImpressoraA4 {

    void imprimirPdf(String nomeDoDocumento, byte[] pdf);
}
