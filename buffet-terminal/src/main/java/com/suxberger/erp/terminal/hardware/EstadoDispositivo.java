package com.suxberger.erp.terminal.hardware;

/** Situação de um dispositivo para as telas: o que está configurado e se funciona. */
public record EstadoDispositivo(Situacao situacao, String descricao) {

    public enum Situacao {
        NAO_CONFIGURADO,
        PRONTO,
        ERRO
    }

    public static EstadoDispositivo naoConfigurado() {
        return new EstadoDispositivo(Situacao.NAO_CONFIGURADO, "Não configurado");
    }

    public static EstadoDispositivo pronto(String descricao) {
        return new EstadoDispositivo(Situacao.PRONTO, descricao);
    }

    public static EstadoDispositivo erro(String descricao) {
        return new EstadoDispositivo(Situacao.ERRO, descricao);
    }

    public boolean pronto() {
        return situacao == Situacao.PRONTO;
    }
}
