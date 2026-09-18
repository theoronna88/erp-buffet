package com.suxberger.erp.contrato.catalogo;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public record SalvarProduto(
        @NotBlank @Size(max = 80) String nome,
        @NotNull UUID categoriaId,
        @NotNull TipoProduto tipo,

        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2)
        BigDecimal preco,

        @Size(max = 40) String codigoBarras,
        boolean ativo) {}
