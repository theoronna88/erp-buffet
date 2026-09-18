package com.suxberger.erp.contrato.financeiro;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** @param fundoTroco dinheiro na gaveta na abertura */
public record AbrirSessaoCaixa(
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2)
        BigDecimal fundoTroco) {}
