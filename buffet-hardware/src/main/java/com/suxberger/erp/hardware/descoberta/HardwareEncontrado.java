package com.suxberger.erp.hardware.descoberta;

import java.util.List;

/** Portas seriais e impressoras instaladas encontradas no computador. */
public record HardwareEncontrado(List<String> portasSeriais, List<String> impressorasDoSistema) {

    public HardwareEncontrado {
        portasSeriais = List.copyOf(portasSeriais);
        impressorasDoSistema = List.copyOf(impressorasDoSistema);
    }
}
