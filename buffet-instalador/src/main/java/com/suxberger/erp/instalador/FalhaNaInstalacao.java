package com.suxberger.erp.instalador;

/** Um passo não pôde ser concluído; a mensagem vai para o técnico. */
public class FalhaNaInstalacao extends RuntimeException {

    public FalhaNaInstalacao(String mensagem) {
        super(mensagem);
    }

    public FalhaNaInstalacao(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
