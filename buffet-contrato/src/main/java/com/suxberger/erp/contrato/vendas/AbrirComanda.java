package com.suxberger.erp.contrato.vendas;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record AbrirComanda(@Min(1) @Max(99_999) int numero) {}
