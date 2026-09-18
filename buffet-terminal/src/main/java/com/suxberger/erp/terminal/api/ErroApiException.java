package com.suxberger.erp.terminal.api;

import com.suxberger.erp.contrato.erro.ProblemaApi;

/** O servidor respondeu com erro (Problem Details). A tela decide a mensagem ao operador pelo {@link #codigo()}. */
public class ErroApiException extends RuntimeException {

    private final ProblemaApi problema;

    public ErroApiException(ProblemaApi problema) {
        super(problema.codigo() + ": " + problema.detail());
        this.problema = problema;
    }

    public ProblemaApi problema() {
        return problema;
    }

    public String codigo() {
        return problema.codigo();
    }

    public int status() {
        return problema.status();
    }
}
