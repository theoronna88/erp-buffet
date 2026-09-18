package com.suxberger.erp.contrato.hardware;

/**
 * Como os terminais enviam as impressões. {@code SIMULADA} grava cada impressão como arquivo numa pasta por
 * impressora cadastrada ({@code impressoes/<nome>/}); é o padrão até as impressoras reais serem integradas.
 */
public enum ModoImpressao {
    SIMULADA,
    REAL
}
