package com.suxberger.erp.hardware;

/** Falha de um dispositivo (porta inexistente, impressora desligada). Não impede o aplicativo de abrir. */
public class ErroDeHardware extends RuntimeException {

    public ErroDeHardware(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }

    public ErroDeHardware(String mensagem) {
        super(mensagem);
    }
}
