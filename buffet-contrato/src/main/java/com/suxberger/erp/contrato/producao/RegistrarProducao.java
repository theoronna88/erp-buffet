package com.suxberger.erp.contrato.producao;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Produção de uma preparação (uma panela, uma reposição): baixa os insumos pela ficha técnica. */
public record RegistrarProducao(
        @NotNull LocalDate data,
        @NotNull UUID preparacaoId,

        @NotNull @DecimalMin("0.001") @Digits(integer = 6, fraction = 3)
        BigDecimal kg) {}
