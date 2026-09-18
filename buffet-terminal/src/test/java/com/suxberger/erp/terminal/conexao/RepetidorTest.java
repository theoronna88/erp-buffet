package com.suxberger.erp.terminal.conexao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.terminal.api.ErroApiException;
import com.suxberger.erp.terminal.api.ServidorIndisponivelException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RepetidorTest {

    private final ScheduledExecutorService relogio = Executors.newSingleThreadScheduledExecutor();
    private final MonitorConexaoTest.ConectorFalso conector = new MonitorConexaoTest.ConectorFalso();
    private final MonitorConexao monitor = new MonitorConexao(
            (tarefa, atraso) -> relogio.schedule(tarefa, atraso.toMillis() / 20, TimeUnit.MILLISECONDS), Runnable::run);

    @AfterEach
    void parar() {
        relogio.shutdownNow();
    }

    @Test
    void repeteAMesmaEscritaDepoisQueAConexaoVolta() throws Exception {
        conector.servidorNoAr = true;
        monitor.definirConector(conector);
        monitor.iniciar();
        monitor.aguardarConexao();

        UUID chave = UUID.randomUUID();
        List<UUID> chavesEnviadas = new CopyOnWriteArrayList<>();
        AtomicInteger chamadas = new AtomicInteger();

        CompletableFuture<String> resultado = CompletableFuture.supplyAsync(() -> {
            try {
                return new Repetidor(monitor).executar(() -> {
                    chavesEnviadas.add(chave);
                    if (chamadas.incrementAndGet() == 1) {
                        conector.servidorNoAr = false;
                        throw new ServidorIndisponivelException("caiu no meio", null);
                    }
                    return "fechada";
                });
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        });

        Thread.sleep(Duration.ofMillis(200));
        assertThat(resultado).isNotDone();
        conector.servidorNoAr = true;

        assertThat(resultado.get(5, TimeUnit.SECONDS)).isEqualTo("fechada");
        assertThat(chavesEnviadas).containsExactly(chave, chave);
    }

    @Test
    void erroDeNegocioNaoEhRepetido() {
        AtomicInteger chamadas = new AtomicInteger();
        ProblemaApi problema = new ProblemaApi(null, null, 422, "fechada", null, "REGRA_DE_NEGOCIO", List.of());

        assertThatThrownBy(() -> new Repetidor(monitor).executar(() -> {
                    chamadas.incrementAndGet();
                    throw new ErroApiException(problema);
                }))
                .isInstanceOf(ErroApiException.class);
        assertThat(chamadas).hasValue(1);
    }
}
