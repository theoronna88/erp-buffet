package com.suxberger.erp.servidor.acesso.terminal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Chaves e tokens aleatórios de 256 bits e o hash com que são guardados. SHA-256 basta (não é preciso BCrypt): o
 * segredo é aleatório, não uma senha escolhida por gente.
 */
public final class Segredos {

    private static final SecureRandom ALEATORIO = new SecureRandom();
    private static final char[] ALFABETO_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private Segredos() {}

    public static String novoSegredo() {
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String hash(String segredo) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(segredo.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Comparação em tempo constante. */
    public static boolean confere(String segredo, String hashGuardado) {
        return MessageDigest.isEqual(
                hash(segredo).getBytes(StandardCharsets.US_ASCII), hashGuardado.getBytes(StandardCharsets.US_ASCII));
    }

    /** Código de pareamento: 8 caracteres fáceis de digitar (sem 0/O, 1/I). */
    static String novoCodigoDePareamento() {
        char[] codigo = new char[8];
        for (int i = 0; i < codigo.length; i++) {
            codigo[i] = ALFABETO_CODIGO[ALEATORIO.nextInt(ALFABETO_CODIGO.length)];
        }
        return new String(codigo);
    }
}
