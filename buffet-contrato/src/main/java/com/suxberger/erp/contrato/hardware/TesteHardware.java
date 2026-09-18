package com.suxberger.erp.contrato.hardware;

import java.time.Instant;
import java.util.UUID;

/** @param resultado o que o terminal relatou (vazio enquanto {@code SOLICITADO}) */
public record TesteHardware(
        UUID id,
        UUID terminalId,
        TipoTesteHardware tipo,
        StatusTesteHardware status,
        String resultado,
        Instant criadoEm,
        Instant concluidoEm) {}
