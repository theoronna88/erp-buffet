package com.suxberger.erp.terminal.api;

/** O servidor não respondeu (rede, servidor desligado, timeout). Leva o terminal à tela de reconexão. */
public class ServidorIndisponivelException extends RuntimeException {

    public ServidorIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
