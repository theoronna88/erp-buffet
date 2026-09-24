package com.suxberger.erp.hardware.impressao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.hardware.ErroDeHardware;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** Uma "impressora" de mentira na porta local: um ServerSocket que guarda o que cada conexão enviou. */
class ImpressoraEscPosRedeTest {

    private static final ImpressoraEscPosRede.Tempos RAPIDO =
            new ImpressoraEscPosRede.Tempos(Duration.ofMillis(300), Duration.ofSeconds(5), Duration.ofMillis(100));

    private static final DocumentoImpressao COMPROVANTE = DocumentoImpressao.novo("Comprovante 42")
            .destaque("COMANDA 42")
            .colunas("Total", "R$ 10,00")
            .corte()
            .construir();

    @Test
    void enviaOsBytesEscPosDoDocumento() throws Exception {
        try (ImpressoraFalsa falsa = new ImpressoraFalsa()) {
            impressora(falsa.porta()).imprimir(COMPROVANTE);

            assertThat(falsa.recebidos(1)).singleElement().isEqualTo(ComandosEscPos.documento(COMPROVANTE, 48, true));
        }
    }

    @Test
    void gavetaRecebeOPulso() throws Exception {
        try (ImpressoraFalsa falsa = new ImpressoraFalsa()) {
            impressora(falsa.porta()).abrirGaveta();

            assertThat(falsa.recebidos(1)).singleElement().isEqualTo(ComandosEscPos.abrirGaveta());
        }
    }

    @Test
    void doisTerminaisNaMesmaTermicaAoMesmoTempoNaoPerdemComprovante() throws Exception {
        try (ImpressoraFalsa falsa = new ImpressoraFalsa()) {
            List<CompletableFuture<Void>> envios = List.of(
                    CompletableFuture.runAsync(() -> impressora(falsa.porta()).imprimir(COMPROVANTE)),
                    CompletableFuture.runAsync(() -> impressora(falsa.porta()).imprimir(COMPROVANTE)),
                    CompletableFuture.runAsync(() -> impressora(falsa.porta()).abrirGaveta()));
            CompletableFuture.allOf(envios.toArray(CompletableFuture[]::new)).get(10, TimeUnit.SECONDS);

            assertThat(falsa.recebidos(3)).hasSize(3);
        }
    }

    @Test
    void tentaDeNovoAteAImpressoraAtender() throws Exception {
        int porta = portaLivre();
        CompletableFuture<Void> envio =
                CompletableFuture.runAsync(() -> impressora(porta).imprimir(COMPROVANTE));
        Thread.sleep(500);

        try (ImpressoraFalsa falsa = new ImpressoraFalsa(porta)) {
            envio.get(10, TimeUnit.SECONDS);
            assertThat(falsa.recebidos(1)).hasSize(1);
        }
    }

    @Test
    void impressoraDesligadaViraErroDepoisDoPrazo() throws Exception {
        int porta = portaLivre();
        var tempos =
                new ImpressoraEscPosRede.Tempos(Duration.ofMillis(100), Duration.ofMillis(300), Duration.ofMillis(50));

        assertThatThrownBy(() -> new ImpressoraEscPosRede("Térmica Caixa", "127.0.0.1", porta, 48, true, tempos)
                        .imprimir(COMPROVANTE))
                .isInstanceOf(ErroDeHardware.class)
                .hasMessageContaining("Térmica Caixa")
                .hasMessageContaining("não respondeu");
    }

    @Test
    void semIpNaoCria() {
        assertThatThrownBy(() -> new ImpressoraEscPosRede("Térmica Caixa", " ", 9100, 48, true))
                .isInstanceOf(ErroDeHardware.class)
                .hasMessageContaining("sem IP");
    }

    private static ImpressoraEscPosRede impressora(int porta) {
        return new ImpressoraEscPosRede("Térmica Caixa", "127.0.0.1", porta, 48, true, RAPIDO);
    }

    private static int portaLivre() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    /** Atende uma conexão por vez, como as térmicas de rede, e guarda o que recebeu em cada uma. */
    private static final class ImpressoraFalsa implements AutoCloseable {

        private final ServerSocket servidor;
        private final CopyOnWriteArrayList<byte[]> recebidos = new CopyOnWriteArrayList<>();
        private final Thread atendente;

        ImpressoraFalsa() throws IOException {
            this(0);
        }

        ImpressoraFalsa(int porta) throws IOException {
            servidor = new ServerSocket();
            servidor.setReuseAddress(true);
            servidor.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), porta));
            atendente = Thread.ofPlatform().daemon().start(this::atender);
        }

        int porta() {
            return servidor.getLocalPort();
        }

        List<byte[]> recebidos(int esperados) throws InterruptedException {
            long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (recebidos.size() < esperados && System.nanoTime() < limite) {
                Thread.sleep(20);
            }
            return List.copyOf(recebidos);
        }

        private void atender() {
            while (!servidor.isClosed()) {
                try (Socket conexao = servidor.accept();
                        InputStream entrada = conexao.getInputStream()) {
                    recebidos.add(entrada.readAllBytes());
                } catch (IOException e) {
                    return;
                }
            }
        }

        @Override
        public void close() throws Exception {
            servidor.close();
            atendente.join(1000);
        }
    }
}
