package com.suxberger.erp.hardware.impressao;

/** Impressora térmica (e a gaveta ligada nela). Chamadas bloqueantes: rode fora da thread da interface. */
public interface Impressora {

    void imprimir(DocumentoImpressao documento);

    /** Pulso para abrir a gaveta ligada nesta impressora. */
    void abrirGaveta();
}
