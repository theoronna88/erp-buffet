package com.suxberger.erp.contrato.estoque;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/** Contagem física: o saldo passa a ser o contado, e a diferença vira um ajuste ao custo médio. */
public record RegistrarInventario(
        @NotNull UUID insumoId,

        @NotNull @DecimalMin("0") @Digits(integer = 9, fraction = 3)
        BigDecimal contado,

        @Size(max = 200) String observacao) {}
