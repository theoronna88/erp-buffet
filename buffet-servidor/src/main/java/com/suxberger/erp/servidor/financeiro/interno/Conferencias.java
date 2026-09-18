package com.suxberger.erp.servidor.financeiro.interno;

import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Linhas da conferência (esperado × contado) e o registro do fechamento: justificativa e decisão do gerente. */
@Repository
class Conferencias {

    record Fechamento(
            boolean divergente,
            String justificativa,
            DecisaoFechamentoCaixa decisao,
            String parecer,
            UUID aprovador,
            Instant decididoEm) {}

    private final JdbcClient jdbc;

    Conferencias(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void gravarLinhas(UUID sessao, List<ConferenciaCaixa.Linha> linhas) {
        jdbc.sql("DELETE FROM financeiro_conferencia_caixa WHERE sessao_id = :sessao")
                .param("sessao", sessao)
                .update();
        for (ConferenciaCaixa.Linha linha : linhas) {
            jdbc.sql("""
                            INSERT INTO financeiro_conferencia_caixa
                                (sessao_id, forma, esperado, contado, diferenca, contado_operador)
                            VALUES (:sessao, :forma, :esperado, :contado, :diferenca, :operador)
                            """)
                    .param("sessao", sessao)
                    .param("forma", linha.forma().name())
                    .param("esperado", linha.esperado())
                    .param("contado", linha.contado())
                    .param("diferenca", linha.diferenca())
                    .param("operador", linha.contadoPeloOperador())
                    .update();
        }
    }

    List<ConferenciaCaixa.Linha> linhas(UUID sessao) {
        return jdbc
                .sql("""
                        SELECT forma, esperado, contado, diferenca, contado_operador FROM financeiro_conferencia_caixa
                         WHERE sessao_id = :sessao
                        """)
                .param("sessao", sessao)
                .query((rs, n) -> new ConferenciaCaixa.Linha(
                        FormaPagamento.valueOf(rs.getString("forma")),
                        rs.getBigDecimal("esperado"),
                        rs.getBigDecimal("contado"),
                        rs.getBigDecimal("diferenca"),
                        rs.getBigDecimal("contado_operador")))
                .list()
                .stream()
                .sorted(java.util.Comparator.comparing(ConferenciaCaixa.Linha::forma))
                .toList();
    }

    void registrarContagem(UUID sessao, boolean divergente, String justificativa, UUID operador, Instant quando) {
        jdbc.sql("""
                        INSERT INTO financeiro_fechamento_caixa
                            (sessao_id, divergente, justificativa_operador, operador_id, contado_em)
                        VALUES (:sessao, :divergente, :justificativa, :operador, :quando)
                        """)
                .param("sessao", sessao)
                .param("divergente", divergente)
                .param("justificativa", justificativa)
                .param("operador", operador)
                .param("quando", Timestamp.from(quando))
                .update();
    }

    void registrarDecisao(UUID sessao, DecisaoFechamentoCaixa decisao, String parecer, UUID aprovador, Instant quando) {
        jdbc.sql("""
                        UPDATE financeiro_fechamento_caixa
                           SET decisao = :decisao, parecer = :parecer, aprovador_id = :aprovador, decidido_em = :quando
                         WHERE sessao_id = :sessao
                        """)
                .param("decisao", decisao.name())
                .param("parecer", parecer)
                .param("aprovador", aprovador)
                .param("quando", Timestamp.from(quando))
                .param("sessao", sessao)
                .update();
    }

    Optional<Fechamento> fechamento(UUID sessao) {
        return jdbc.sql("""
                        SELECT divergente, justificativa_operador, decisao, parecer, aprovador_id, decidido_em
                          FROM financeiro_fechamento_caixa WHERE sessao_id = :sessao
                        """)
                .param("sessao", sessao)
                .query((rs, n) -> new Fechamento(
                        rs.getBoolean("divergente"),
                        rs.getString("justificativa_operador"),
                        Optional.ofNullable(rs.getString("decisao"))
                                .map(DecisaoFechamentoCaixa::valueOf)
                                .orElse(null),
                        rs.getString("parecer"),
                        rs.getObject("aprovador_id", UUID.class),
                        Optional.ofNullable(rs.getTimestamp("decidido_em"))
                                .map(Timestamp::toInstant)
                                .orElse(null)))
                .optional();
    }
}
