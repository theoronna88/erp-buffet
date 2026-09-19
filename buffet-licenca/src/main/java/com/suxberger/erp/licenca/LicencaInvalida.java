package com.suxberger.erp.licenca;

/** Arquivo de licença que não pode ser aceito; a mensagem vai para o técnico. */
public class LicencaInvalida extends RuntimeException {

    public LicencaInvalida(String mensagem) {
        super(mensagem);
    }
}
