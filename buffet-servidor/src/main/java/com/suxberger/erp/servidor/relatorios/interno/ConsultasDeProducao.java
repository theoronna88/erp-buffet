package com.suxberger.erp.servidor.relatorios.interno;

import com.suxberger.erp.contrato.relatorios.RelatorioDeProducao;
import com.suxberger.erp.contrato.relatorios.RelatorioDeVendas;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultas diretas às tabelas de produção (exceção declarada no {@code package-info}). As sobras são valoradas por
 * dia e preparação, ao custo por kg produzido naquele dia; depois somadas no período.
 */
@Component
@Transactional(readOnly = true)
class ConsultasDeProducao {

    private static final String POR_DIA = """
            WITH prod AS (
                SELECT data, preparacao_id, sum(kg) AS kg, sum(custo) AS custo
                  FROM producao_lancamento
                 WHERE NOT cancelado AND data BETWEEN :de AND :ate
                 GROUP BY data, preparacao_id),
            sob AS (
                SELECT data, preparacao_id,
                       coalesce(sum(kg) FILTER (WHERE destino = 'DESCARTE'), 0) AS descartado,
                       coalesce(sum(kg) FILTER (WHERE destino = 'REAPROVEITAMENTO'), 0) AS reaproveitado
                  FROM producao_sobra
                 WHERE data BETWEEN :de AND :ate
                 GROUP BY data, preparacao_id),
            dia AS (
                SELECT p.preparacao_id, p.kg, p.custo,
                       coalesce(s.descartado, 0) AS descartado, coalesce(s.reaproveitado, 0) AS reaproveitado,
                       round(p.custo * coalesce(s.descartado, 0) / p.kg, 2) AS valor_descartado,
                       round(p.custo * coalesce(s.reaproveitado, 0) / p.kg, 2) AS valor_reaproveitado
                  FROM prod p LEFT JOIN sob s ON s.data = p.data AND s.preparacao_id = p.preparacao_id)
            """;

    private final JdbcClient jdbc;
    private final ConsultasDeVendas vendas;

    ConsultasDeProducao(JdbcClient jdbc, ConsultasDeVendas vendas) {
        this.jdbc = jdbc;
        this.vendas = vendas;
    }

    RelatorioDeProducao producao(LocalDate de, LocalDate ate, ZoneId fuso) {
        List<RelatorioDeProducao.PorPreparacao> porPreparacao = jdbc.sql(POR_DIA + """
                        SELECT pr.nome, sum(d.kg) AS kg, sum(d.custo) AS custo, sum(d.descartado) AS descartado,
                               sum(d.valor_descartado) AS valor_descartado, sum(d.reaproveitado) AS reaproveitado,
                               sum(d.valor_reaproveitado) AS valor_reaproveitado
                          FROM dia d JOIN producao_preparacao pr ON pr.id = d.preparacao_id
                         GROUP BY pr.nome ORDER BY pr.nome
                        """)
                .param("de", de)
                .param("ate", ate)
                .query((rs, n) -> {
                    BigDecimal kg = rs.getBigDecimal("kg");
                    BigDecimal custo = rs.getBigDecimal("custo");
                    BigDecimal descartado = rs.getBigDecimal("descartado");
                    BigDecimal reaproveitado = rs.getBigDecimal("reaproveitado");
                    return new RelatorioDeProducao.PorPreparacao(
                            rs.getString("nome"),
                            kg,
                            custo,
                            custo.divide(kg, 4, RoundingMode.HALF_UP),
                            descartado,
                            rs.getBigDecimal("valor_descartado"),
                            reaproveitado,
                            rs.getBigDecimal("valor_reaproveitado"),
                            kg.subtract(descartado).subtract(reaproveitado),
                            percentual(descartado, kg));
                })
                .list();

        BigDecimal produzido = soma(porPreparacao, RelatorioDeProducao.PorPreparacao::produzidoKg, 3);
        BigDecimal custo = soma(porPreparacao, RelatorioDeProducao.PorPreparacao::custoProduzido, 2);
        BigDecimal reaproveitado = soma(porPreparacao, RelatorioDeProducao.PorPreparacao::reaproveitadoKg, 3);
        BigDecimal valorReaproveitado = soma(porPreparacao, RelatorioDeProducao.PorPreparacao::valorReaproveitado, 2);
        BigDecimal descartado = soma(porPreparacao, RelatorioDeProducao.PorPreparacao::descartadoKg, 3);
        BigDecimal valorDescartado = soma(porPreparacao, RelatorioDeProducao.PorPreparacao::valorDescartado, 2);
        BigDecimal custoDoDia = custo.subtract(valorReaproveitado);
        RelatorioDeVendas.Resumo vendido = vendas.vendas(de, ate, fuso).resumo();
        BigDecimal pesoVendido =
                BigDecimal.valueOf(vendido.pesoGramas()).divide(BigDecimal.valueOf(1000), 3, RoundingMode.HALF_UP);
        return new RelatorioDeProducao(
                de,
                ate,
                new RelatorioDeProducao.Resumo(
                        produzido,
                        custo,
                        reaproveitado,
                        valorReaproveitado,
                        custoDoDia,
                        descartado,
                        valorDescartado,
                        percentual(descartado, produzido),
                        produzido.subtract(descartado).subtract(reaproveitado),
                        pesoVendido,
                        vendido.total(),
                        vendido.total().signum() == 0 ? null : percentual(custoDoDia, vendido.total())),
                porPreparacao);
    }

    /** {@code parte ÷ todo × 100}, com 1 casa (zero se o todo for zero). */
    static BigDecimal percentual(BigDecimal parte, BigDecimal todo) {
        return todo.signum() == 0
                ? BigDecimal.ZERO.setScale(1)
                : parte.multiply(BigDecimal.valueOf(100)).divide(todo, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal soma(
            List<RelatorioDeProducao.PorPreparacao> linhas,
            java.util.function.Function<RelatorioDeProducao.PorPreparacao, BigDecimal> campo,
            int escala) {
        return linhas.stream()
                .map(campo)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(escala, RoundingMode.HALF_UP);
    }
}
