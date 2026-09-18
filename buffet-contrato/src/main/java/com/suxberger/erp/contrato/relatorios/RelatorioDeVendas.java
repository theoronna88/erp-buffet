package com.suxberger.erp.contrato.relatorios;

import com.suxberger.erp.contrato.vendas.FormaPagamento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Vendas de um período (datas no fuso do restaurante, inclusive): comandas fechadas, por hora, por forma de
 * pagamento e por operador, peso vendido, ticket médio, e as exceções (itens e comandas cancelados, descontos) com
 * quem autorizou.
 */
public record RelatorioDeVendas(
        LocalDate de,
        LocalDate ate,
        Resumo resumo,
        List<PorHora> porHora,
        List<PorForma> porForma,
        List<PorOperador> porOperador,
        List<ItemCancelado> itensCancelados,
        List<ComandaCancelada> comandasCanceladas,
        List<Desconto> descontos) {

    /**
     * @param total já com os descontos
     * @param pesoGramas soma das pesagens não canceladas
     */
    public record Resumo(
            int comandas,
            BigDecimal total,
            BigDecimal ticketMedio,
            long pesoGramas,
            BigDecimal descontos,
            int itensCancelados,
            BigDecimal valorCancelado) {}

    public record PorHora(int hora, int comandas, BigDecimal total) {}

    /** @param valor abatido da conta (em dinheiro, sem o troco) */
    public record PorForma(FormaPagamento forma, int comandas, BigDecimal valor) {}

    /** @param operador quem fechou as comandas */
    public record PorOperador(String operador, int comandas, BigDecimal total) {}

    /** @param autorizador o gerente que autorizou (ou o próprio operador, se tinha a permissão) */
    public record ItemCancelado(
            Instant em,
            int comanda,
            String descricao,
            BigDecimal valor,
            String motivo,
            String operador,
            String autorizador) {}

    public record ComandaCancelada(
            Instant em, int comanda, BigDecimal total, String motivo, String operador, String autorizador) {}

    public record Desconto(
            Instant em, int comanda, BigDecimal valor, String motivo, String operador, String autorizador) {}
}
