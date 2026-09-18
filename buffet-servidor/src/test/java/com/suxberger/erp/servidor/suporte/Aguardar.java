package com.suxberger.erp.servidor.suporte;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.function.BooleanSupplier;

/** Espera por efeitos assíncronos (ouvintes de eventos entre módulos). */
public final class Aguardar {

    private Aguardar() {}

    public static void ate(String descricao, BooleanSupplier condicao) {
        long limite = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (System.nanoTime() < limite) {
            if (condicao.getAsBoolean()) {
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        assertThat(condicao.getAsBoolean()).as(descricao).isTrue();
    }
}
