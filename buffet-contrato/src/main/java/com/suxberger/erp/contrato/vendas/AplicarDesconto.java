package com.suxberger.erp.contrato.vendas;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** Desconto em reais (substitui o anterior; zero remove). Exige autorização. */
public record AplicarDesconto(
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2)
        BigDecimal valor,

        @NotBlank String motivo) {}
