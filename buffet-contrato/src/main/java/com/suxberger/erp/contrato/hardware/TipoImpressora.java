package com.suxberger.erp.contrato.hardware;

/** Tipos de impressora cadastrada (decisão D19 do plano). */
public enum TipoImpressora {
    /** Térmica ESC/POS na rede, com IP fixo; pode ser compartilhada por vários terminais. */
    TERMICA_REDE,
    /** Térmica USB que o driver expõe como porta COM; só serve ao terminal onde está ligada. */
    TERMICA_SERIAL,
    /** Impressora A4 (DANFE da nota grande, relatórios). */
    A4;

    public boolean termica() {
        return this != A4;
    }
}
