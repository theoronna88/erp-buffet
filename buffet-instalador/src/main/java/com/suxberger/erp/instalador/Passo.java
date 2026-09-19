package com.suxberger.erp.instalador;

/** Um passo da instalação, mostrado ao técnico pelo nome. */
public interface Passo {

    String nome();

    /** @throws FalhaNaInstalacao se não puder concluir */
    void executar(Contexto contexto) throws Exception;
}
