package com.suxberger.erp.contrato.estoque;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Cadastro do insumo. Saldo e custo só mudam por entrada, produção e inventário. */
public record SalvarInsumo(
        @NotBlank @Size(max = 80) String nome,
        @NotNull Unidade unidade,

        @NotNull @DecimalMin("0") @Digits(integer = 9, fraction = 3)
        BigDecimal estoqueMinimo,

        boolean ativo) {}
