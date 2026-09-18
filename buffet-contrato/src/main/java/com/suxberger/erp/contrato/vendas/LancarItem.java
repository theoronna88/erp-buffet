package com.suxberger.erp.contrato.vendas;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record LancarItem(
        @NotNull UUID produtoId, @Min(1) @Max(999) int quantidade) {}
