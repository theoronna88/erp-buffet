package com.suxberger.erp.hardware.descoberta;

import com.fazecast.jSerialComm.SerialPort;
import java.util.Arrays;
import java.util.List;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Portas seriais do computador (jSerialComm; é aí que aparece a térmica USB-serial, como {@code COM4}) e impressoras
 * instaladas no sistema ({@code javax.print}). Uma parte que falhe devolve lista vazia e não impede a outra.
 */
public class DescobertaHardwareReal implements DescobertaHardware {

    private static final Logger log = LoggerFactory.getLogger(DescobertaHardwareReal.class);

    @Override
    public HardwareEncontrado descobrir() {
        return new HardwareEncontrado(portasSeriais(), impressorasDoSistema());
    }

    private static List<String> portasSeriais() {
        try {
            return Arrays.stream(SerialPort.getCommPorts())
                    .map(SerialPort::getSystemPortName)
                    .distinct()
                    .sorted()
                    .toList();
        } catch (RuntimeException | LinkageError e) {
            // LinkageError: a biblioteca nativa do jSerialComm não carregou neste sistema.
            log.warn("Não foi possível listar as portas seriais: {}", e.toString());
            return List.of();
        }
    }

    private static List<String> impressorasDoSistema() {
        try {
            return Arrays.stream(PrintServiceLookup.lookupPrintServices(null, null))
                    .map(PrintService::getName)
                    .distinct()
                    .sorted()
                    .toList();
        } catch (RuntimeException e) {
            log.warn("Não foi possível listar as impressoras do sistema: {}", e.toString());
            return List.of();
        }
    }
}
