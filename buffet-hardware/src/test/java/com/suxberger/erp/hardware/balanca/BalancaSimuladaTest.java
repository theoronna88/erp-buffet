package com.suxberger.erp.hardware.balanca;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;

class BalancaSimuladaTest {

    @Test
    void roteiroEntregaAsLeiturasNaOrdemERepeteAUltima() throws InterruptedException {
        List<LeituraPeso> recebidas = new CopyOnWriteArrayList<>();
        BalancaSimulada.FonteDeLeituras roteiro = BalancaSimulada.roteiro(
                List.of(new LeituraPeso.Instavel(), new LeituraPeso.Estavel(520), new LeituraPeso.Estavel(0)));

        try (BalancaSimulada balanca = new BalancaSimulada(roteiro, Duration.ofMillis(10))) {
            balanca.iniciar(recebidas::add);
            Thread.sleep(150);
        }

        assertThat(recebidas.subList(0, 4))
                .containsExactly(
                        new LeituraPeso.Instavel(),
                        new LeituraPeso.Estavel(520),
                        new LeituraPeso.Estavel(0),
                        new LeituraPeso.Estavel(0));
    }

    @Test
    void pararInterrompeAsLeituras() throws InterruptedException {
        List<LeituraPeso> recebidas = new CopyOnWriteArrayList<>();
        BalancaSimulada balanca = new BalancaSimulada(() -> new LeituraPeso.Estavel(0), Duration.ofMillis(10));
        balanca.iniciar(recebidas::add);
        Thread.sleep(50);

        balanca.parar();
        int quantidade = recebidas.size();
        Thread.sleep(50);

        assertThat(recebidas).hasSize(quantidade);
    }
}
