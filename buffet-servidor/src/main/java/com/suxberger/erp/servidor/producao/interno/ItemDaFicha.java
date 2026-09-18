package com.suxberger.erp.servidor.producao.interno;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.util.UUID;

/** Quantidade de um insumo para uma receita. */
@Embeddable
record ItemDaFicha(
        @Column(nullable = false) UUID insumoId,
        @Column(nullable = false) BigDecimal quantidade) {}
