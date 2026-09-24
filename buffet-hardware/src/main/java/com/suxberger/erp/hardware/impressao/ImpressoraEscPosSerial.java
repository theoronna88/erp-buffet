package com.suxberger.erp.hardware.impressao;

import com.fazecast.jSerialComm.SerialPort;
import com.fazecast.jSerialComm.SerialPortInvalidPortException;
import com.suxberger.erp.hardware.ErroDeHardware;
import java.time.Duration;
import java.time.Instant;

/**
 * Térmica USB que o driver expõe como porta COM (ou porta serial de verdade). Só serve ao terminal onde está ligada.
 * A porta é aberta por impressão e fechada em seguida, o que deixa o cabo ser religado sem reiniciar o terminal.
 */
public class ImpressoraEscPosSerial extends ImpressoraEscPos {

    /** Prazo para a impressora aceitar os bytes (inclui esvaziar o buffer de saída antes de fechar a porta). */
    private static final Duration PRAZO_DE_ESCRITA = Duration.ofSeconds(10);

    private final String porta;
    private final int baud;

    public ImpressoraEscPosSerial(String nome, String porta, int baud, int colunas, boolean cortarPapel) {
        super(nome, colunas, cortarPapel);
        if (porta == null || porta.isBlank()) {
            throw new ErroDeHardware("Impressora " + nome + " sem porta COM cadastrada.");
        }
        this.porta = porta.strip();
        this.baud = baud;
    }

    @Override
    protected String destino() {
        return porta;
    }

    @Override
    protected void enviar(byte[] bytes) {
        SerialPort serial = abrir();
        try {
            int escritos = serial.writeBytes(bytes, bytes.length);
            if (escritos != bytes.length) {
                throw new ErroDeHardware("A impressora " + nome + " (" + porta
                        + ") parou de receber: desligada, sem papel ou cabo solto.");
            }
            esvaziar(serial);
        } finally {
            serial.closePort();
        }
    }

    private SerialPort abrir() {
        SerialPort serial;
        try {
            serial = SerialPort.getCommPort(porta);
        } catch (SerialPortInvalidPortException e) {
            throw new ErroDeHardware("A porta " + porta + " não existe neste computador (impressora " + nome + ").", e);
        }
        serial.setComPortParameters(baud, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        serial.setFlowControl(SerialPort.FLOW_CONTROL_DISABLED);
        serial.setComPortTimeouts(SerialPort.TIMEOUT_WRITE_BLOCKING, 0, (int) PRAZO_DE_ESCRITA.toMillis());
        if (!serial.openPort()) {
            throw new ErroDeHardware("Não foi possível abrir a porta " + porta + " (impressora " + nome
                    + "): cabo desconectado, impressora desligada ou porta em uso por outro programa.");
        }
        return serial;
    }

    /** Espera o driver entregar tudo antes de fechar a porta; fechar antes pode descartar o fim do documento. */
    private void esvaziar(SerialPort serial) {
        Instant limite = Instant.now().plus(PRAZO_DE_ESCRITA);
        while (serial.bytesAwaitingWrite() > 0) {
            if (Instant.now().isAfter(limite)) {
                throw new ErroDeHardware("A impressora " + nome + " (" + porta
                        + ") não terminou de receber: desligada, sem papel ou cabo solto.");
            }
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ErroDeHardware("Impressão interrompida.", e);
            }
        }
    }
}
