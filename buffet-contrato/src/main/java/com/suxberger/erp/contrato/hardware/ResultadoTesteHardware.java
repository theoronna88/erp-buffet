package com.suxberger.erp.contrato.hardware;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** O terminal devolve o resultado do teste que executou. */
public record ResultadoTesteHardware(
        boolean ok, @NotBlank @Size(max = 1000) String descricao) {}
