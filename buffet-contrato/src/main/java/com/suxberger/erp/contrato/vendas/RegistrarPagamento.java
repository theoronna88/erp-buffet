package com.suxberger.erp.contrato.vendas;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** @param valor em dinheiro, o valor entregue pelo cliente (o excedente vira troco) */
public record RegistrarPagamento(
        @NotNull FormaPagamento forma,

        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2)
        BigDecimal valor) {}
