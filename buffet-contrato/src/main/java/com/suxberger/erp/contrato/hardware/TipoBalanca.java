package com.suxberger.erp.contrato.hardware;

public enum TipoBalanca {
    TOLEDO_PRT1,
    URANO,
    SIMULADA,
    NENHUMA;

    /** Balança real ligada numa porta serial (ou adaptador USB-serial), que exige a porta configurada. */
    public boolean serial() {
        return this == TOLEDO_PRT1 || this == URANO;
    }
}
