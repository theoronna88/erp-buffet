package com.suxberger.erp.contrato.relatorios;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Custo da produção e desperdício num período (seção 4.4 do plano). Cada sobra é valorada ao custo por kg da sua
 * preparação no dia. Custo do dia = produzido − reaproveitado (que fica para o dia seguinte); desperdício = descarte.
 */
public record RelatorioDeProducao(LocalDate de, LocalDate ate, Resumo resumo, List<PorPreparacao> porPreparacao) {

    /**
     * @param servidoKg produzido − sobras (o que saiu do buffet)
     * @param pesoVendidoKg pesagens das comandas fechadas no período
     * @param faturamento total vendido no período
     * @param cmvPercentual custo do dia ÷ faturamento × 100; nulo sem faturamento
     */
    public record Resumo(
            BigDecimal produzidoKg,
            BigDecimal custoProduzido,
            BigDecimal reaproveitadoKg,
            BigDecimal valorReaproveitado,
            BigDecimal custoDoDia,
            BigDecimal descartadoKg,
            BigDecimal valorDescartado,
            BigDecimal desperdicioPercentual,
            BigDecimal servidoKg,
            BigDecimal pesoVendidoKg,
            BigDecimal faturamento,
            BigDecimal cmvPercentual) {}

    /** @param desperdicioPercentual kg descartados ÷ kg produzidos × 100 */
    public record PorPreparacao(
            String preparacao,
            BigDecimal produzidoKg,
            BigDecimal custoProduzido,
            BigDecimal custoPorKg,
            BigDecimal descartadoKg,
            BigDecimal valorDescartado,
            BigDecimal reaproveitadoKg,
            BigDecimal valorReaproveitado,
            BigDecimal servidoKg,
            BigDecimal desperdicioPercentual) {}
}
