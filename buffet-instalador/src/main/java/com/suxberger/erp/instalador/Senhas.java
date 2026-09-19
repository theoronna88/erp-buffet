package com.suxberger.erp.instalador;

import java.security.SecureRandom;

/** Senhas do banco geradas na instalação: ninguém precisa conhecê-las. Só letras e números (sem aspas a escapar). */
public final class Senhas {

    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final SecureRandom SORTEIO = new SecureRandom();

    private Senhas() {}

    public static String gerar(int tamanho) {
        StringBuilder senha = new StringBuilder(tamanho);
        for (int i = 0; i < tamanho; i++) {
            senha.append(ALFABETO.charAt(SORTEIO.nextInt(ALFABETO.length())));
        }
        return senha.toString();
    }
}
