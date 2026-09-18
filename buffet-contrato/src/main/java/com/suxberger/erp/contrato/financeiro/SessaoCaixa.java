package com.suxberger.erp.contrato.financeiro;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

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
        List<ResumoPorForma> resumo) {}
