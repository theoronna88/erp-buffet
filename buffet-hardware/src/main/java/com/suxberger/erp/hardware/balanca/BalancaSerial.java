package com.suxberger.erp.hardware.balanca;

import com.fazecast.jSerialComm.SerialPort;
import com.fazecast.jSerialComm.SerialPortInvalidPortException;
import com.suxberger.erp.hardware.ErroDeHardware;
import java.time.Duration;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Balança pela porta serial ou pelo adaptador USB-serial (seção 12.1 do plano): Toledo (Prix 3) no protocolo Prt1 ou
 * Urano. Uma thread de plataforma envia {@code ENQ}, espera a resposta até o prazo, interpreta pelo {@link Protocolo}
 * e repete. Sem resposta, entrega {@link LeituraPeso.SemResposta}; depois de algumas falhas seguidas fecha e reabre a
 * porta, o que religa a balança sozinho quando o cabo volta.
 */
public class BalancaSerial implements Balanca {

    /** Interpreta os bytes recebidos depois do {@code ENQ}; vazio enquanto a resposta não estiver completa. */
    @FunctionalInterface
    public interface Protocolo {
        Optional<LeituraPeso> interpretar(byte[] bytes, int tamanho);
    }

    /** Porta serial vista pela balança. Existe para os testes trocarem a porta real por uma falsa. */
    public interface Canal extends AutoCloseable {

        /** @throws ErroDeHardware se a porta não existe ou não abre */
        void abrir();

        void descartarEntrada();

        void escrever(byte[] bytes);

        /** Lê o que houver, esperando no máximo o prazo; devolve 0 se nada chegou. */
        int ler(byte[] destino, int deslocamento, Duration prazo);

        @Override
        void close();
    }

    /** Tempos do laço de leitura. */
    public record Tempos(Duration resposta, Duration entreLeituras, Duration antesDeReabrir, int falhasParaReabrir) {
        public static final Tempos TOLEDO =
                new Tempos(Duration.ofMillis(300), Duration.ofMillis(150), Duration.ofSeconds(1), 5);

        /** A Urano demora mais para responder e manda texto mais longo. */
        public static final Tempos URANO =
                new Tempos(Duration.ofMillis(800), Duration.ofMillis(150), Duration.ofSeconds(1), 5);
    }

    private static final Logger log = LoggerFactory.getLogger(BalancaSerial.class);

    private final String porta;
    private final Canal canal;
    private final Protocolo protocolo;
    private final Tempos tempos;
    private Thread leitor;
    private volatile boolean ativa;

    public static BalancaSerial toledoPrt1(String porta, int baud) {
        return new BalancaSerial(porta, new CanalSerial(validar(porta), baud), QuadroPrt1::interpretar, Tempos.TOLEDO);
    }

    public static BalancaSerial urano(String porta, int baud) {
        return new BalancaSerial(
                porta, new CanalSerial(validar(porta), baud), RespostaUrano::interpretar, Tempos.URANO);
    }

    public BalancaSerial(String porta, Canal canal, Protocolo protocolo, Tempos tempos) {
        this.porta = porta;
        this.canal = canal;
        this.protocolo = protocolo;
        this.tempos = tempos;
    }

    private static String validar(String porta) {
        if (porta == null || porta.isBlank()) {
            throw new ErroDeHardware("Balança sem porta COM configurada.");
        }
        return porta.strip();
    }

    @Override
    public synchronized void iniciar(Consumer<LeituraPeso> ouvinte) {
        parar();
        ativa = true;
        leitor = Thread.ofPlatform().name("balanca-" + porta).daemon().start(() -> ler(ouvinte));
    }

    @Override
    public synchronized void parar() {
        ativa = false;
        if (leitor != null) {
            leitor.interrupt();
            try {
                leitor.join(tempos.resposta().plus(tempos.antesDeReabrir()).toMillis() + 500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            leitor = null;
        }
    }

    private void ler(Consumer<LeituraPeso> ouvinte) {
        boolean aberta = false;
        int falhas = 0;
        try {
            while (ativa) {
                if (!aberta) {
                    aberta = abrir();
                    if (!aberta) {
                        ouvinte.accept(new LeituraPeso.SemResposta());
                        Thread.sleep(tempos.antesDeReabrir());
                        continue;
                    }
                }
                LeituraPeso leitura;
                boolean caiu = false;
                try {
                    leitura = pedirPeso();
                } catch (ErroDeHardware e) {
                    log.warn("Balança em {}: {}", porta, e.getMessage());
                    leitura = new LeituraPeso.SemResposta();
                    caiu = true;
                }
                ouvinte.accept(leitura);
                falhas = leitura instanceof LeituraPeso.SemResposta ? falhas + 1 : 0;
                if (caiu || falhas >= tempos.falhasParaReabrir()) {
                    log.warn("Balança em {} sem resposta {} vez(es) seguidas; reabrindo a porta", porta, falhas);
                    canal.close();
                    aberta = false;
                    falhas = 0;
                    Thread.sleep(tempos.antesDeReabrir());
                    continue;
                }
                Thread.sleep(tempos.entreLeituras());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            log.error("Leitura da balança em {} interrompida", porta, e);
            ouvinte.accept(new LeituraPeso.SemResposta());
        } finally {
            canal.close();
        }
    }

    private boolean abrir() {
        try {
            canal.abrir();
            log.info("Balança aberta em {}", porta);
            return true;
        } catch (ErroDeHardware e) {
            log.debug("Balança em {}: {}", porta, e.getMessage());
            return false;
        }
    }

    private LeituraPeso pedirPeso() {
        canal.descartarEntrada();
        canal.escrever(new byte[] {QuadroPrt1.ENQ});
        byte[] recebidos = new byte[256];
        int tamanho = 0;
        long limite = System.nanoTime() + tempos.resposta().toNanos();
        while (tamanho < recebidos.length) {
            long restante = limite - System.nanoTime();
            if (restante <= 0) {
                break;
            }
            tamanho += canal.ler(recebidos, tamanho, Duration.ofNanos(restante));
            Optional<LeituraPeso> leitura = protocolo.interpretar(recebidos, tamanho);
            if (leitura.isPresent()) {
                return leitura.get();
            }
        }
        if (tamanho > 0) {
            log.debug("Balança em {}: resposta inválida {}", porta, hex(recebidos, tamanho));
        }
        return new LeituraPeso.SemResposta();
    }

    private static String hex(byte[] bytes, int tamanho) {
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < tamanho; i++) {
            texto.append(String.format("%02X ", bytes[i]));
        }
        return texto.toString().strip();
    }

    /** Porta serial real (jSerialComm): 8 bits, sem paridade, 1 stop bit, sem controle de fluxo. */
    static final class CanalSerial implements Canal {

        private final String porta;
        private final int baud;
        private SerialPort serial;

        CanalSerial(String porta, int baud) {
            this.porta = porta;
            this.baud = baud;
        }

        @Override
        public void abrir() {
            SerialPort nova;
            try {
                nova = SerialPort.getCommPort(porta);
            } catch (SerialPortInvalidPortException e) {
                throw new ErroDeHardware("A porta " + porta + " não existe neste computador (balança).", e);
            }
            nova.setComPortParameters(baud, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
            nova.setFlowControl(SerialPort.FLOW_CONTROL_DISABLED);
            if (!nova.openPort()) {
                throw new ErroDeHardware("Não foi possível abrir a porta " + porta
                        + " (balança): cabo desconectado ou porta em uso por outro programa.");
            }
            serial = nova;
        }

        @Override
        public void descartarEntrada() {
            serial.flushIOBuffers();
        }

        @Override
        public void escrever(byte[] bytes) {
            if (serial.writeBytes(bytes, bytes.length) != bytes.length) {
                throw new ErroDeHardware("A balança em " + porta + " parou de receber.");
            }
        }

        @Override
        public int ler(byte[] destino, int deslocamento, Duration prazo) {
            serial.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, (int) Math.max(1, prazo.toMillis()), 0);
            int lidos = serial.readBytes(destino, destino.length - deslocamento, deslocamento);
            if (lidos < 0) {
                throw new ErroDeHardware("A porta " + porta + " da balança foi desconectada.");
            }
            return lidos;
        }

        @Override
        public void close() {
            if (serial != null) {
                serial.closePort();
                serial = null;
            }
        }
    }
}
