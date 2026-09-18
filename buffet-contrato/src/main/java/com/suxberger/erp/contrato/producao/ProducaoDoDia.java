package com.suxberger.erp.contrato.producao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Produção e sobras de um dia, com o total por preparação (sem os lançamentos cancelados). */
public record ProducaoDoDia(
        LocalDate data, List<LancamentoProducao> lancamentos, List<Sobra> sobras, List<PorPreparacao> porPreparacao) {

    public record PorPreparacao(
            UUID preparacaoId, String preparacao, BigDecimal produzidoKg, BigDecimal custo, BigDecimal sobraKg) {}
}
