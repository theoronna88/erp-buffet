package com.suxberger.erp.contrato.financeiro;

import com.suxberger.erp.contrato.vendas.FormaPagamento;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ValorPorForma(
        @NotNull FormaPagamento forma,
        @NotNull @DecimalMin("0.00") BigDecimal valor) {}
