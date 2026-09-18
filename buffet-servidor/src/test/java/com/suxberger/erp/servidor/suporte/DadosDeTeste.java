package com.suxberger.erp.servidor.suporte;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/** Valores únicos para testes que compartilham o mesmo banco. */
public final class DadosDeTeste {

    private static final AtomicInteger PROXIMO_PIN =
            new AtomicInteger(100_000 + ThreadLocalRandom.current().nextInt(400_000));

    private DadosDeTeste() {}

    /** PIN de 6 dígitos que nenhum outro teste desta execução usa. */
    public static String pinUnico() {
        return String.valueOf(PROXIMO_PIN.getAndIncrement());
    }

    public static String nomeUnico(String prefixo) {
        return prefixo + " " + UUID.randomUUID().toString().substring(0, 8);
    }
}
