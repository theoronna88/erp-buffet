package com.suxberger.erp.contrato.estoque;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Entrada de mercadoria: recalcula o custo médio.
 *
 * @param valorTotal quanto foi pago pela quantidade toda
 */
public record RegistrarEntrada(
        @NotNull UUID insumoId,

        @NotNull @DecimalMin("0.001") @Digits(integer = 9, fraction = 3)
        BigDecimal quantidade,

        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2)
        BigDecimal valorTotal,

        @Size(max = 80) String fornecedor,
        @Size(max = 40) String documento) {}
