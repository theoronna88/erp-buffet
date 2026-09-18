package com.suxberger.erp.contrato.producao;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record Sobra(
        UUID id,
        LocalDate data,
        UUID preparacaoId,
        String preparacao,
        String cuba,
        BigDecimal kg,
        DestinoSobra destino,
        String operador,
        Instant registradoEm) {}
