package com.suxberger.erp.hardware.balanca;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Balança para desenvolvimento e testes, sem equipamento. Entrega uma leitura a cada intervalo, vinda de uma
 * {@link FonteDeLeituras}: um roteiro fixo (testes) ou o ciclo automático com pesos sorteados.
 */
public class BalancaSimulada implements Balanca {

    /** De onde vem a próxima leitura. */
    @FunctionalInterface
    public interface FonteDeLeituras extends Supplier<LeituraPeso> {}

    private final FonteDeLeituras fonte;
    private final Duration intervalo;
    private ScheduledExecutorService relogio;
    private ScheduledFuture<?> tarefa;

    public BalancaSimulada(FonteDeLeituras fonte, Duration intervalo) {
        this.fonte = fonte;
        this.intervalo = intervalo;
    }

    /** Roteiro fixo: entrega as leituras na ordem e depois repete a última. */
    public static FonteDeLeituras roteiro(List<LeituraPeso> leituras) {
        int[] posicao = {0};
        return () -> leituras.get(Math.min(posicao[0]++, leituras.size() - 1));
    }

    @Override
    public synchronized void iniciar(Consumer<LeituraPeso> ouvinte) {
        parar();
        relogio = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "balanca-simulada");
            thread.setDaemon(true);
            return thread;
        });
        tarefa = relogio.scheduleAtFixedRate(
                () -> ouvinte.accept(fonte.get()), 0, intervalo.toMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public synchronized void parar() {
        if (tarefa != null) {
            tarefa.cancel(false);
            tarefa = null;
        }
        if (relogio != null) {
            relogio.shutdownNow();
            relogio = null;
        }
    }
}
