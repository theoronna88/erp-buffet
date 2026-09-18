package com.suxberger.erp.contrato.producao;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SalvarPreparacao(
        @NotBlank @Size(max = 80) String nome,

        @NotNull @DecimalMin("0.001") @Digits(integer = 6, fraction = 3)
        BigDecimal rendimentoKg,

        boolean ativa,
        @NotEmpty @Size(max = 60) List<@Valid Item> itens) {

    public record Item(
            @NotNull UUID insumoId,

            @NotNull @DecimalMin("0.001") @Digits(integer = 9, fraction = 3)
            BigDecimal quantidade) {}
}
