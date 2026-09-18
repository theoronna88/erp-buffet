package com.suxberger.erp.contrato.producao;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** @param custo valor dos insumos baixados (custo médio do momento do lançamento) */
public record LancamentoProducao(
        UUID id,
        LocalDate data,
        UUID preparacaoId,
        String preparacao,
        BigDecimal kg,
        BigDecimal custo,
        String operador,
        Instant registradoEm,
        boolean cancelado,
        String motivoCancelamento) {}
