package com.suxberger.erp.hardware.descoberta;

import java.util.List;

/** Lista fixa, até a descoberta real (jSerialComm e javax.print) ser integrada. */
public class DescobertaHardwareSimulada implements DescobertaHardware {

    @Override
    public HardwareEncontrado descobrir() {
        return new HardwareEncontrado(List.of("COM1", "COM3", "COM4"), List.of("Impressora-Teste"));
    }
}
