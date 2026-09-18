package com.suxberger.erp.servidor.vendas;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Evento público: comanda fechada foi reaberta (invariante 8). O financeiro estorna os recebimentos do fechamento
 * desfeito, na mesma sessão de caixa; o fiscal cancela o documento desse fechamento.
 *
 * @param fechamento o fechamento desfeito (o mesmo número de {@link ComandaFechada#fechamento()})
 */
public record ComandaReaberta(
        UUID comandaId,
        int numero,
        int fechamento,
        UUID sessaoCaixaId,
        UUID operadorId,
        Instant reabertaEm,
        BigDecimal total,
        List<ComandaFechada.Recebimento> recebimentos,
        String motivo) {}
