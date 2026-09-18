package com.suxberger.erp.contrato.vendas;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Comanda com itens e valores calculados pelo servidor. */
public record Comanda(
        UUID id,
        int numero,
        StatusComanda status,
        Instant abertaEm,
        List<ItemComanda> itens,
        BigDecimal subtotal,
        BigDecimal desconto,
        BigDecimal total,
        long versao) {}
