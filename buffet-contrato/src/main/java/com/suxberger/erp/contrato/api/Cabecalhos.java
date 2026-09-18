package com.suxberger.erp.contrato.api;

/** Nomes dos cabeçalhos HTTP próprios da API. */
public final class Cabecalhos {

    /** UUID gerado pelo terminal uma vez por intenção do operador (seção 9.6 do plano). */
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    /** Presente com valor {@code true} quando a resposta é a repetição de uma resposta já gravada. */
    public static final String IDEMPOTENCY_REPLAYED = "Idempotency-Replayed";

    private Cabecalhos() {}
}
