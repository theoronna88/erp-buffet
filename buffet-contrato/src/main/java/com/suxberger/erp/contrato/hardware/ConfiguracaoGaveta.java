package com.suxberger.erp.contrato.hardware;

import java.util.UUID;

/** @param impressoraId térmica onde a gaveta está ligada (abre por pulso nela); {@code null}: sem gaveta */
public record ConfiguracaoGaveta(UUID impressoraId) {

    public static ConfiguracaoGaveta nenhuma() {
        return new ConfiguracaoGaveta(null);
    }
}
