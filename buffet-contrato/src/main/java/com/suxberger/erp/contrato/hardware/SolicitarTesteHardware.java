package com.suxberger.erp.contrato.hardware;

import jakarta.validation.constraints.NotNull;

public record SolicitarTesteHardware(@NotNull TipoTesteHardware tipo) {}
