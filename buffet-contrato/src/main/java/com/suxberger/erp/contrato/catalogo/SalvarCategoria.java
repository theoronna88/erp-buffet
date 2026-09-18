package com.suxberger.erp.contrato.catalogo;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SalvarCategoria(
        @NotBlank @Size(max = 60) String nome, @Min(0) int ordem) {}
