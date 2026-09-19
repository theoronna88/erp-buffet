package com.suxberger.erp.licenca;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Chaves Ed25519 da empresa. A pública vai dentro do servidor e do instalador ({@code chave-publica.txt}); a privada
 * fica só com a empresa, fora do repositório.
 */
public final class Chaves {

    static final String RECURSO_PUBLICA = "/com/suxberger/erp/licenca/chave-publica.txt";

    private Chaves() {}

    public static KeyPair gerarPar() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Chave pública da empresa, embutida no programa. */
    public static PublicKey publicaDaEmpresa() {
        try (InputStream recurso = Chaves.class.getResourceAsStream(RECURSO_PUBLICA)) {
            if (recurso == null) {
                throw new IllegalStateException("Chave pública da licença ausente: " + RECURSO_PUBLICA);
            }
            return publica(new String(recurso.readAllBytes(), StandardCharsets.US_ASCII));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static PublicKey publica(String base64) {
        try {
            return KeyFactory.getInstance("Ed25519")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(limpar(base64))));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Chave pública inválida: " + e.getMessage(), e);
        }
    }

    public static PrivateKey privada(String base64) {
        try {
            return KeyFactory.getInstance("Ed25519")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(limpar(base64))));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Chave privada inválida: " + e.getMessage(), e);
        }
    }

    public static String base64(PublicKey chave) {
        return Base64.getEncoder().encodeToString(chave.getEncoded());
    }

    public static String base64(PrivateKey chave) {
        return Base64.getEncoder().encodeToString(chave.getEncoded());
    }

    /** Ignora comentários ({@code #}) e espaços, para arquivos de chave com explicação. */
    private static String limpar(String texto) {
        StringBuilder chave = new StringBuilder();
        for (String linha : texto.split("\\R")) {
            if (!linha.strip().startsWith("#")) {
                chave.append(linha.strip());
            }
        }
        return chave.toString();
    }
}
