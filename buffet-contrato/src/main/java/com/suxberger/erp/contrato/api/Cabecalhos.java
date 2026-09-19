package com.suxberger.erp.contrato.api;

/** Nomes dos cabeçalhos HTTP próprios da API. */
public final class Cabecalhos {

    /** UUID gerado pelo terminal uma vez por intenção do operador (seção 9.6 do plano). */
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    /** Presente com valor {@code true} quando a resposta é a repetição de uma resposta já gravada. */
    public static final String IDEMPOTENCY_REPLAYED = "Idempotency-Replayed";

    /** Identificação do terminal pareado, em toda requisição (seção 9.5 do plano). */
    public static final String TERMINAL_ID = "X-Terminal-Id";

    public static final String TERMINAL_CHAVE = "X-Terminal-Chave";

    /** Token da sessão do operador: {@code Authorization: Bearer <token>}. */
    public static final String AUTORIZACAO = "Authorization";

    public static final String PREFIXO_BEARER = "Bearer ";

    /** PIN de um segundo operador que autoriza uma ação restrita na mesma requisição. */
    public static final String AUTORIZADOR_PIN = "X-Autorizador-Pin";

    /** Versão do aplicativo do terminal, conferida pelo servidor em toda requisição. */
    public static final String VERSAO_APP = "X-Versao-App";

    private Cabecalhos() {}
}
