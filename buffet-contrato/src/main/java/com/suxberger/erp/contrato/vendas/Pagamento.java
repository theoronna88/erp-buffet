package com.suxberger.erp.contrato.vendas;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** @param valorRecebido só em dinheiro: o que o cliente entregou ({@code troco = valorRecebido - valor}) */
public record Pagamento(
        UUID id,
        FormaPagamento forma,
        BigDecimal valor,
        BigDecimal valorRecebido,
        BigDecimal troco,
        Instant registradoEm) {}
