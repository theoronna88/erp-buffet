package com.suxberger.erp.contrato.acesso;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** {@code POST /api/v1/sessoes}. */
public record Login(
        @NotNull @Pattern(regexp = "\\d{4,6}", message = "PIN deve ter de 4 a 6 dígitos")
        String pin) {}
