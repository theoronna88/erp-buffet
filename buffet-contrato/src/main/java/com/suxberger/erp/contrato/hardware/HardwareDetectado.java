package com.suxberger.erp.contrato.hardware;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** O que o terminal encontrou no computador ao conectar: oferecido como opção na tela de configuração. */
public record HardwareDetectado(
        @NotNull List<String> portasSeriais, @NotNull List<String> impressorasDoSistema) {

    public static HardwareDetectado vazio() {
        return new HardwareDetectado(List.of(), List.of());
    }
}
