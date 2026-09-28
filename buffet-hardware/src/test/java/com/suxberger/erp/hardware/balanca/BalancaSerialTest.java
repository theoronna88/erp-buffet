package com.suxberger.erp.hardware.balanca;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.hardware.ErroDeHardware;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BalancaSerialTest {

    private static final BalancaSerial.Tempos RAPIDO =
            new BalancaSerial.Tempos(Duration.ofMillis(20), Duration.ofMillis(1), Duration.ofMillis(5), 3);

    /** Balança falsa: responde a cada ENQ com a próxima resposta do roteiro, em pedaços para simular a serial. */
    private static final class CanalFalso implements BalancaSerial.Canal {

        final Deque<String> respostas = new ArrayDeque<>();
        final AtomicInteger aberturas = new AtomicInteger();
        final AtomicInteger enqs = new AtomicInteger();
        volatile boolean desconectado;
        private byte[] pendente = new byte[0];
        private int posicao;

        @Override
        public synchronized void abrir() {
            if (desconectado) {
                throw new ErroDeHardware("porta ausente");
            }
            aberturas.incrementAndGet();
        }

        @Override
        public synchronized void descartarEntrada() {
            pendente = new byte[0];
            posicao = 0;
        }

        @Override
        public synchronized void escrever(byte[] bytes) {
            if (desconectado) {
                throw new ErroDeHardware("cabo solto");
            }
            assertThat(bytes).containsExactly(QuadroPrt1.ENQ);
            enqs.incrementAndGet();
            String resposta = respostas.isEmpty() ? null : respostas.poll();
            pendente = resposta == null ? new byte[0] : resposta.getBytes(StandardCharsets.US_ASCII);
            posicao = 0;
        }

        @Override
        public int ler(byte[] destino, int deslocamento, Duration prazo) {
            synchronized (this) {
                if (posicao < pendente.length) {
                    int quantos = Math.min(3, Math.min(pendente.length - posicao, destino.length - deslocamento));
                    System.arraycopy(pendente, posicao, destino, deslocamento, quantos);
                    posicao += quantos;
                    return quantos;
                }
            }
            try {
                Thread.sleep(prazo);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return 0;
        }

        @Override
        public void close() {}
    }

    private static void esperar(java.util.function.BooleanSupplier condicao) throws InterruptedException {
        long limite = System.currentTimeMillis() + 2000;
        while (!condicao.getAsBoolean() && System.currentTimeMillis() < limite) {
            Thread.sleep(5);
        }
        assertThat(condicao.getAsBoolean()).isTrue();
    }

    @Test
    void enviaEnqEEntregaAsLeiturasNaOrdem() throws InterruptedException {
        CanalFalso canal = new CanalFalso();
        canal.respostas.addAll(List.of("\u0002IIIII\u0003", "\u000200520\u0003", "\u000200000\u0003"));
        List<LeituraPeso> recebidas = new CopyOnWriteArrayList<>();

        try (BalancaSerial balanca = new BalancaSerial("COM3", canal, QuadroPrt1::interpretar, RAPIDO)) {
            balanca.iniciar(recebidas::add);
            esperar(() -> recebidas.size() >= 3);
        }

        assertThat(recebidas.subList(0, 3))
                .containsExactly(new LeituraPeso.Instavel(), new LeituraPeso.Estavel(520), new LeituraPeso.Estavel(0));
    }

    @Test
    void uranoLeTextoSemQuadro() throws InterruptedException {
        CanalFalso canal = new CanalFalso();
        canal.respostas.addAll(List.of("   PESO: 0,520kg", " * PESO: 0,520kg"));
        List<LeituraPeso> recebidas = new CopyOnWriteArrayList<>();

        try (BalancaSerial balanca = new BalancaSerial("COM3", canal, RespostaUrano::interpretar, RAPIDO)) {
            balanca.iniciar(recebidas::add);
            esperar(() -> recebidas.size() >= 2);
        }

        assertThat(recebidas.subList(0, 2)).containsExactly(new LeituraPeso.Instavel(), new LeituraPeso.Estavel(520));
    }

    @Test
    void semRespostaSeguidaReabreAPorta() throws InterruptedException {
        CanalFalso canal = new CanalFalso();
        List<LeituraPeso> recebidas = new CopyOnWriteArrayList<>();

        try (BalancaSerial balanca = new BalancaSerial("COM3", canal, QuadroPrt1::interpretar, RAPIDO)) {
            balanca.iniciar(recebidas::add);
            esperar(() -> canal.aberturas.get() >= 2);
        }

        assertThat(recebidas).first().isEqualTo(new LeituraPeso.SemResposta());
    }

    @Test
    void caboReconectadoVoltaALer() throws InterruptedException {
        CanalFalso canal = new CanalFalso();
        canal.desconectado = true;
        List<LeituraPeso> recebidas = new CopyOnWriteArrayList<>();

        try (BalancaSerial balanca = new BalancaSerial("COM3", canal, QuadroPrt1::interpretar, RAPIDO)) {
            balanca.iniciar(recebidas::add);
            esperar(() -> recebidas.size() >= 2);
            assertThat(recebidas).allMatch(l -> l instanceof LeituraPeso.SemResposta);

            synchronized (canal) {
                canal.respostas.addAll(List.of("\u000200310\u0003", "\u000200310\u0003", "\u000200310\u0003"));
                canal.desconectado = false;
            }
            esperar(() -> recebidas.contains(new LeituraPeso.Estavel(310)));
        }
    }

    @Test
    void pararEncerraAsLeituras() throws InterruptedException {
        CanalFalso canal = new CanalFalso();
        List<LeituraPeso> recebidas = new CopyOnWriteArrayList<>();
        BalancaSerial balanca = new BalancaSerial("COM3", canal, QuadroPrt1::interpretar, RAPIDO);
        balanca.iniciar(recebidas::add);
        esperar(() -> !recebidas.isEmpty());

        balanca.parar();
        int quantidade = recebidas.size();
        Thread.sleep(50);

        assertThat(recebidas).hasSize(quantidade);
    }
}
