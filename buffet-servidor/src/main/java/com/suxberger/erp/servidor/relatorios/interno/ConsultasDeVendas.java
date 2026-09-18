package com.suxberger.erp.servidor.relatorios.interno;

import com.suxberger.erp.contrato.relatorios.RelatorioDeVendas;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultas diretas às tabelas de vendas, acesso e auditoria (exceção declarada no {@code package-info}). Uma comanda
 * conta no dia em que foi fechada; a reaberta só volta a contar quando fechar de novo.
 */
@Component
@Transactional(readOnly = true)
class ConsultasDeVendas {

    /** Comandas fechadas no período, com total (itens não cancelados menos desconto) e peso. */
    private static final String FECHADAS = """
            WITH fechadas AS (
                SELECT c.id, c.numero, c.fechada_em, c.fechada_por_operador_id, c.desconto,
                       coalesce(sum(i.valor_total) FILTER (WHERE NOT i.cancelado), 0) - c.desconto AS total,
                       coalesce(sum(i.peso_gramas) FILTER (WHERE NOT i.cancelado AND i.tipo = 'PESADO'), 0) AS peso
                  FROM vendas_comanda c
                  LEFT JOIN vendas_item_comanda i ON i.comanda_id = c.id
                 WHERE c.status = 'FECHADA' AND c.fechada_em >= :inicio AND c.fechada_em < :fim
                 GROUP BY c.id)
            """;

    private final JdbcClient jdbc;

    ConsultasDeVendas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    RelatorioDeVendas vendas(LocalDate de, LocalDate ate, ZoneId fuso) {
        Instant inicio = de.atStartOfDay(fuso).toInstant();
        Instant fim = ate.plusDays(1).atStartOfDay(fuso).toInstant();
        return new RelatorioDeVendas(
                de,
                ate,
                resumo(inicio, fim),
                porHora(inicio, fim, fuso),
                porForma(inicio, fim),
                porOperador(inicio, fim),
                itensCancelados(inicio, fim),
                comandasCanceladas(inicio, fim),
                descontos(inicio, fim));
    }

    private RelatorioDeVendas.Resumo resumo(Instant inicio, Instant fim) {
        record Totais(int comandas, BigDecimal total, long peso, BigDecimal descontos) {}
        Totais totais = periodo(jdbc.sql(FECHADAS + """
                        SELECT count(*) AS comandas, coalesce(sum(total), 0) AS total, coalesce(sum(peso), 0) AS peso,
                               coalesce(sum(desconto), 0) AS descontos
                          FROM fechadas
                        """), inicio, fim)
                .query((rs, n) -> new Totais(
                        rs.getInt("comandas"),
                        rs.getBigDecimal("total"),
                        rs.getLong("peso"),
                        rs.getBigDecimal("descontos")))
                .single();
        record Cancelados(int itens, BigDecimal valor) {}
        Cancelados cancelados = periodo(jdbc.sql("""
                        SELECT count(*) AS itens, coalesce(sum(valor_total), 0) AS valor FROM vendas_item_comanda
                         WHERE cancelado AND cancelado_em >= :inicio AND cancelado_em < :fim
                        """), inicio, fim)
                .query((rs, n) -> new Cancelados(rs.getInt("itens"), rs.getBigDecimal("valor")))
                .single();
        BigDecimal ticketMedio = totais.comandas() == 0
                ? BigDecimal.ZERO.setScale(2)
                : totais.total().divide(BigDecimal.valueOf(totais.comandas()), 2, RoundingMode.HALF_UP);
        return new RelatorioDeVendas.Resumo(
                totais.comandas(),
                totais.total().setScale(2),
                ticketMedio,
                totais.peso(),
                totais.descontos().setScale(2),
                cancelados.itens(),
                cancelados.valor().setScale(2));
    }

    private List<RelatorioDeVendas.PorHora> porHora(Instant inicio, Instant fim, ZoneId fuso) {
        return periodo(jdbc.sql(FECHADAS + """
                        SELECT extract(HOUR FROM fechada_em AT TIME ZONE :fuso)::int AS hora, count(*) AS comandas,
                               sum(total) AS total
                          FROM fechadas GROUP BY 1 ORDER BY 1
                        """), inicio, fim)
                .param("fuso", fuso.getId())
                .query((rs, n) -> new RelatorioDeVendas.PorHora(
                        rs.getInt("hora"), rs.getInt("comandas"), rs.getBigDecimal("total")))
                .list();
    }

    private List<RelatorioDeVendas.PorForma> porForma(Instant inicio, Instant fim) {
        return periodo(jdbc.sql(FECHADAS + """
                        SELECT p.forma, count(DISTINCT p.comanda_id) AS comandas, sum(p.valor) AS valor
                          FROM fechadas f JOIN vendas_pagamento p ON p.comanda_id = f.id
                         GROUP BY p.forma ORDER BY valor DESC
                        """), inicio, fim)
                .query((rs, n) -> new RelatorioDeVendas.PorForma(
                        FormaPagamento.valueOf(rs.getString("forma")),
                        rs.getInt("comandas"),
                        rs.getBigDecimal("valor")))
                .list();
    }

    private List<RelatorioDeVendas.PorOperador> porOperador(Instant inicio, Instant fim) {
        return periodo(jdbc.sql(FECHADAS + """
                        SELECT coalesce(o.nome, '—') AS operador, count(*) AS comandas, sum(f.total) AS total
                          FROM fechadas f LEFT JOIN acesso_operador o ON o.id = f.fechada_por_operador_id
                         GROUP BY 1 ORDER BY total DESC
                        """), inicio, fim)
                .query((rs, n) -> new RelatorioDeVendas.PorOperador(
                        rs.getString("operador"), rs.getInt("comandas"), rs.getBigDecimal("total")))
                .list();
    }

    private List<RelatorioDeVendas.ItemCancelado> itensCancelados(Instant inicio, Instant fim) {
        return periodo(jdbc.sql("""
                        SELECT i.cancelado_em, c.numero, i.descricao, i.valor_total, i.motivo_cancelamento,
                               coalesce(o.nome, '—') AS operador, coalesce(a.nome, o.nome, '—') AS autorizador
                          FROM vendas_item_comanda i
                          JOIN vendas_comanda c ON c.id = i.comanda_id
                          LEFT JOIN acesso_operador o ON o.id = i.cancelado_por_operador_id
                          LEFT JOIN acesso_operador a ON a.id = i.autorizado_por_operador_id
                         WHERE i.cancelado AND i.cancelado_em >= :inicio AND i.cancelado_em < :fim
                         ORDER BY i.cancelado_em
                        """), inicio, fim)
                .query((rs, n) -> new RelatorioDeVendas.ItemCancelado(
                        rs.getTimestamp("cancelado_em").toInstant(),
                        rs.getInt("numero"),
                        rs.getString("descricao"),
                        rs.getBigDecimal("valor_total"),
                        rs.getString("motivo_cancelamento"),
                        rs.getString("operador"),
                        rs.getString("autorizador")))
                .list();
    }

    private List<RelatorioDeVendas.ComandaCancelada> comandasCanceladas(Instant inicio, Instant fim) {
        return periodo(jdbc.sql("""
                        SELECT c.cancelada_em, c.numero, c.motivo_cancelamento,
                               coalesce(sum(i.valor_total) FILTER (WHERE NOT i.cancelado), 0) - c.desconto AS total,
                               coalesce(o.nome, '—') AS operador, coalesce(a.nome, o.nome, '—') AS autorizador
                          FROM vendas_comanda c
                          LEFT JOIN vendas_item_comanda i ON i.comanda_id = c.id
                          LEFT JOIN acesso_operador o ON o.id = c.cancelada_por_operador_id
                          LEFT JOIN acesso_operador a ON a.id = c.cancelamento_autorizado_por
                         WHERE c.status = 'CANCELADA' AND c.cancelada_em >= :inicio AND c.cancelada_em < :fim
                         GROUP BY c.id, o.nome, a.nome
                         ORDER BY c.cancelada_em
                        """), inicio, fim)
                .query((rs, n) -> new RelatorioDeVendas.ComandaCancelada(
                        rs.getTimestamp("cancelada_em").toInstant(),
                        rs.getInt("numero"),
                        rs.getBigDecimal("total"),
                        rs.getString("motivo_cancelamento"),
                        rs.getString("operador"),
                        rs.getString("autorizador")))
                .list();
    }

    /** Descontos pela trilha de auditoria (quem deu e quem autorizou). */
    private List<RelatorioDeVendas.Desconto> descontos(Instant inicio, Instant fim) {
        return periodo(jdbc.sql("""
                        SELECT d.ocorrido_em, (d.detalhes ->> 'numero')::int AS numero,
                               (d.detalhes ->> 'valor')::numeric(12, 2) AS valor, d.detalhes ->> 'motivo' AS motivo,
                               coalesce(o.nome, '—') AS operador, coalesce(a.nome, o.nome, '—') AS autorizador
                          FROM plataforma_auditoria d
                          LEFT JOIN acesso_operador o ON o.id = d.operador_id
                          LEFT JOIN acesso_operador a ON a.id = d.autorizador_id
                         WHERE d.acao = 'DAR_DESCONTO' AND d.ocorrido_em >= :inicio AND d.ocorrido_em < :fim
                         ORDER BY d.ocorrido_em
                        """), inicio, fim)
                .query((rs, n) -> new RelatorioDeVendas.Desconto(
                        rs.getTimestamp("ocorrido_em").toInstant(),
                        rs.getInt("numero"),
                        rs.getBigDecimal("valor"),
                        rs.getString("motivo"),
                        rs.getString("operador"),
                        rs.getString("autorizador")))
                .list();
    }

    private static JdbcClient.StatementSpec periodo(JdbcClient.StatementSpec sql, Instant inicio, Instant fim) {
        return sql.param("inicio", Timestamp.from(inicio)).param("fim", Timestamp.from(fim));
    }
}
