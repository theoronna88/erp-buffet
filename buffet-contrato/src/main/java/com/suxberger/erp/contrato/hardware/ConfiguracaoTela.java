package com.suxberger.erp.contrato.hardware;

import jakarta.validation.constraints.Min;

/** @param bloqueioInatividadeSegundos 0 desliga o bloqueio por inatividade */
public record ConfiguracaoTela(boolean telaCheia, @Min(0) int bloqueioInatividadeSegundos) {

    public static ConfiguracaoTela padrao() {
        return new ConfiguracaoTela(false, 300);
    }
}
