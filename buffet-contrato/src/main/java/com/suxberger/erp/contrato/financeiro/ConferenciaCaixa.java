package com.suxberger.erp.contrato.financeiro;

import com.suxberger.erp.contrato.vendas.FormaPagamento;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Esperado × contado no fechamento do caixa (seção 4.3 do plano). */
public record ConferenciaCaixa(
        UUID sessaoId,
        Instant abertaEm,
        Instant fechadaEm,
        BigDecimal fundoTroco,
        int comandasFechadas,
        List<Linha> linhas,
        BigDecimal diferencaTotal) {

    /** @param diferenca contado − esperado (negativo: falta) */
    public record Linha(FormaPagamento forma, BigDecimal esperado, BigDecimal contado, BigDecimal diferenca) {}
}
