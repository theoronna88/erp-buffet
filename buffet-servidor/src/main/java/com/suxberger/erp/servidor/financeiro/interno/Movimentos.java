package com.suxberger.erp.servidor.financeiro.interno;

import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.servidor.plataforma.Uuids;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Movimentos do caixa e totais por forma e tipo. */
@Repository
class Movimentos {

    record Total(FormaPagamento forma, TipoMovimento tipo, BigDecimal valor) {}

    private final JdbcClient jdbc;

    Movimentos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Registra o movimento. Movimentos de comanda repetidos (mesma comanda, fechamento, forma e tipo: o reenvio de um
     * evento) são ignorados.
     */
    void registrar(
            UUID sessao,
            TipoMovimento tipo,
            FormaPagamento forma,
            BigDecimal valor,
            UUID comanda,
            Integer fechamento,
            String motivo,
            UUID operador,
            Instant quando) {
        jdbc.sql("""
                        INSERT INTO financeiro_movimento_caixa
                            (id, sessao_id, tipo, forma, valor, comanda_id, fechamento, motivo, operador_id,
                             registrado_em)
                        VALUES (:id, :sessao, :tipo, :forma, :valor, :comanda, :fechamento, :motivo, :operador, :quando)
                        ON CONFLICT (comanda_id, fechamento, forma, tipo) WHERE comanda_id IS NOT NULL DO NOTHING
                        """)
                .param("id", Uuids.novo())
                .param("sessao", sessao)
                .param("tipo", tipo.name())
                .param("forma", forma.name())
                .param("valor", valor)
                .param("comanda", comanda)
                .param("fechamento", fechamento)
                .param("motivo", motivo)
                .param("operador", operador)
                .param("quando", Timestamp.from(quando))
                .update();
    }

    List<Total> totais(UUID sessao) {
        return jdbc.sql("""
                        SELECT forma, tipo, sum(valor) AS valor FROM financeiro_movimento_caixa
                         WHERE sessao_id = :sessao GROUP BY forma, tipo
                        """)
                .param("sessao", sessao)
                .query((rs, n) -> new Total(
                        FormaPagamento.valueOf(rs.getString("forma")),
                        TipoMovimento.valueOf(rs.getString("tipo")),
                        rs.getBigDecimal("valor")))
                .list();
    }

    /** Fechamentos de comanda na sessão, descontados os desfeitos por reabertura. */
    int comandasFechadas(UUID sessao) {
        return jdbc.sql("""
                        SELECT (count(*) FILTER (WHERE tipo = 'VENDA') - count(*) FILTER (WHERE tipo = 'ESTORNO'))::int
                          FROM (SELECT DISTINCT comanda_id, fechamento, tipo FROM financeiro_movimento_caixa
                                 WHERE sessao_id = :sessao AND tipo IN ('VENDA', 'ESTORNO')) f
                        """).param("sessao", sessao).query(Integer.class).single();
    }
}
