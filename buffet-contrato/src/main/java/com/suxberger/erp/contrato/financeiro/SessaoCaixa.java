package com.suxberger.erp.contrato.financeiro;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** @param conferencia só quando o fechamento aguarda aprovação: o que foi contado e a justificativa */
public record SessaoCaixa(
        UUID id,
        UUID terminalId,
        UUID operadorId,
        StatusSessaoCaixa status,
        Instant abertaEm,
        Instant fechadaEm,
        BigDecimal fundoTroco,
        int comandasFechadas,
        BigDecimal totalVendas,
        List<ResumoPorForma> resumo,
        ConferenciaCaixa conferencia) {}
