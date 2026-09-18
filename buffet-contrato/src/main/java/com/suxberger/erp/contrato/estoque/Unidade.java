package com.suxberger.erp.contrato.estoque;

/** Unidade de estoque do insumo; as quantidades das fichas técnicas usam a mesma unidade. */
public enum Unidade {
    KG("kg"),
    L("L"),
    UN("un");

    private final String sigla;

    Unidade(String sigla) {
        this.sigla = sigla;
    }

    public String sigla() {
        return sigla;
    }
}
