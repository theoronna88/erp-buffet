package com.suxberger.erp.contrato.vendas;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Linha da lista de comandas abertas. */
public record ComandaResumo(UUID id, int numero, Instant abertaEm, int quantidadeItens, BigDecimal total) {}
