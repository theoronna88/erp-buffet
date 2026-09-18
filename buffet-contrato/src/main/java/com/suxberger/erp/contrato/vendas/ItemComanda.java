package com.suxberger.erp.contrato.vendas;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Item lançado na comanda.
 *
 * @param pesoGramas e {@code precoKg}: só em itens pesados
 * @param quantidade e {@code precoUnitario}: só em itens unitários
 */
public record ItemComanda(
        UUID id,
        TipoItem tipo,
        UUID produtoId,
        String descricao,
        Integer pesoGramas,
        BigDecimal precoKg,
        Integer quantidade,
        BigDecimal precoUnitario,
        BigDecimal valorTotal,
        Instant lancadoEm,
        UUID terminalId,
        boolean cancelado,
        String motivoCancelamento) {}
