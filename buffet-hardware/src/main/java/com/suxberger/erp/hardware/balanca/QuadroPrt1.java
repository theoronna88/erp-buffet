package com.suxberger.erp.hardware.balanca;

import java.util.Optional;

/**
 * Interpreta a resposta da Toledo ao {@code ENQ} no protocolo Prt1 (seção 12.1 do plano): {@code STX} + peso em ASCII +
 * {@code ETX}. Função pura, separada do acesso à porta.
 *
 * <p>O peso vem em 5 dígitos sem ponto ({@code 00520} = 520 g). Por tolerância a variações de parametrização, aceita
 * também 6 dígitos e peso com ponto ou vírgula decimal, lido em quilos ({@code 0.520}). Letras repetidas indicam o
 * estado: {@code IIIII} instável, {@code NNNNN} negativo, {@code SSSSS} sobrecarga.
 */
public final class QuadroPrt1 {

    public static final byte ENQ = 0x05;
    public static final byte STX = 0x02;
    public static final byte ETX = 0x03;

    private QuadroPrt1() {}

    /**
     * Procura o último quadro completo nos bytes recebidos. Bytes antes do {@code STX} (lixo, eco, resposta atrasada)
     * são ignorados.
     *
     * @return vazio se ainda não chegou um quadro completo
     */
    public static Optional<LeituraPeso> interpretar(byte[] bytes, int tamanho) {
        int fim = -1;
        for (int i = tamanho - 1; i >= 0; i--) {
            if (bytes[i] == ETX) {
                fim = i;
                break;
            }
        }
        if (fim < 0) {
            return Optional.empty();
        }
        int inicio = -1;
        for (int i = fim - 1; i >= 0; i--) {
            if (bytes[i] == STX) {
                inicio = i;
                break;
            }
        }
        if (inicio < 0) {
            return Optional.empty();
        }
        StringBuilder conteudo = new StringBuilder(fim - inicio - 1);
        for (int i = inicio + 1; i < fim; i++) {
            conteudo.append((char) (bytes[i] & 0xFF));
        }
        return Optional.of(conteudo(conteudo.toString().strip()));
    }

    public static Optional<LeituraPeso> interpretar(byte[] bytes) {
        return interpretar(bytes, bytes.length);
    }

    private static LeituraPeso conteudo(String texto) {
        if (texto.isEmpty()) {
            return new LeituraPeso.SemResposta();
        }
        if (repete(texto, 'I')) {
            return new LeituraPeso.Instavel();
        }
        if (repete(texto, 'N')) {
            return new LeituraPeso.Negativo();
        }
        if (repete(texto, 'S')) {
            return new LeituraPeso.Sobrecarga();
        }
        if (texto.matches("\\d{5,6}")) {
            return new LeituraPeso.Estavel(Integer.parseInt(texto));
        }
        if (texto.matches("\\d{1,3}[.,]\\d{3}")) {
            return new LeituraPeso.Estavel(Integer.parseInt(texto.replaceAll("[.,]", "")));
        }
        return new LeituraPeso.SemResposta();
    }

    private static boolean repete(String texto, char letra) {
        return texto.chars().allMatch(c -> c == letra);
    }
}
