package com.suxberger.erp.contrato.hardware;

public enum StatusTesteHardware {
    /** Enviado ao terminal; ainda sem resposta. */
    SOLICITADO,
    OK,
    FALHOU,
    /** O terminal não respondeu a tempo (desligado, sem rede ou aplicativo fechado). */
    SEM_RESPOSTA
}
