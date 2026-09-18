package com.suxberger.erp.terminal.ui;

import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Roda trabalho de I/O fora da thread do JavaFX e entrega o resultado nela (seção 11.3 do plano). Em produção: virtual
 * threads e {@code Platform.runLater}; nos testes, tudo síncrono.
 */
public class Tarefas {

    private final Executor fundo;
    private final Executor interfaceGrafica;

    public Tarefas(Executor fundo, Executor interfaceGrafica) {
        this.fundo = fundo;
        this.interfaceGrafica = interfaceGrafica;
    }

    public static Tarefas sincronas() {
        return new Tarefas(Runnable::run, Runnable::run);
    }

    public <T> void executar(Callable<T> trabalho, Consumer<T> aoConcluir, Consumer<Throwable> aoFalhar) {
        fundo.execute(() -> {
            T resultado;
            try {
                resultado = trabalho.call();
            } catch (Throwable erro) {
                interfaceGrafica.execute(() -> aoFalhar.accept(erro));
                return;
            }
            interfaceGrafica.execute(() -> aoConcluir.accept(resultado));
        });
    }

    public void executar(Runnable trabalho, Runnable aoConcluir, Consumer<Throwable> aoFalhar) {
        executar(
                () -> {
                    trabalho.run();
                    return null;
                },
                nada -> aoConcluir.run(),
                aoFalhar);
    }

    /** Executa na thread da interface. */
    public void naInterface(Runnable acao) {
        interfaceGrafica.execute(acao);
    }
}
