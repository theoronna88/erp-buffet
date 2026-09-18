package com.suxberger.erp.servidor.plataforma;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Gera as chaves primárias ({@code UUID}) na aplicação, na versão 7 (RFC 9562): os 48 bits mais altos são o
 * instante em milissegundos, o que mantém os índices do banco ordenados pela inserção. Dentro do mesmo
 * milissegundo a ordem não é garantida.
 */
public final class Uuids {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Uuids() {}

    public static UUID novo() {
        return v7(System.currentTimeMillis());
    }

    static UUID v7(long epochMillis) {
        byte[] aleatorio = new byte[10];
        ALEATORIO.nextBytes(aleatorio);

        long maisSignificativos = (epochMillis << 16) // 48 bits de instante
                | 0x7000L // versão 7
                | (aleatorio[0] & 0x0FL) << 8
                | (aleatorio[1] & 0xFFL);

        long menosSignificativos = 0;
        for (int i = 2; i < 10; i++) {
            menosSignificativos = (menosSignificativos << 8) | (aleatorio[i] & 0xFFL);
        }
        menosSignificativos = (menosSignificativos & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L; // variante RFC

        return new UUID(maisSignificativos, menosSignificativos);
    }
}
