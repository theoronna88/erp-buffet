package com.suxberger.erp.hardware.descoberta;

/** Lista o hardware do computador (seção 12.3 do plano); quem envia ao servidor é o terminal. */
@FunctionalInterface
public interface DescobertaHardware {

    HardwareEncontrado descobrir();
}
