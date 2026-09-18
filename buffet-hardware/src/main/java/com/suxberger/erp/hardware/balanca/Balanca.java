package com.suxberger.erp.hardware.balanca;

import java.util.function.Consumer;

/** Balança com leitura contínua. As leituras chegam ao ouvinte numa thread da própria balança. */
public interface Balanca extends AutoCloseable {

    void iniciar(Consumer<LeituraPeso> ouvinte);

    void parar();

    @Override
    default void close() {
        parar();
    }
}
