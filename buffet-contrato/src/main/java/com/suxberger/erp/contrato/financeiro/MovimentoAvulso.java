package com.suxberger.erp.contrato.financeiro;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Sangria ou suprimento em dinheiro, com motivo. */
public record MovimentoAvulso(
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2)
        BigDecimal valor,

        @NotBlank @Size(max = 200) String motivo) {}
