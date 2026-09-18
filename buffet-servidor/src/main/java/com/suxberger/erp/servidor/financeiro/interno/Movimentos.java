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

    /** Registra o movimento. Recebimentos de venda repetidos (mesma comanda e forma) são ignorados. */
    void registrar(
            UUID sessao,
            TipoMovimento tipo,
            FormaPagamento forma,
            BigDecimal valor,
            UUID comanda,
            String motivo,
            UUID operador,
            Instant quando) {
        jdbc.sql("""
                        INSERT INTO financeiro_movimento_caixa
                            (id, sessao_id, tipo, forma, valor, comanda_id, motivo, operador_id, registrado_em)
                        VALUES (:id, :sessao, :tipo, :forma, :valor, :comanda, :motivo, :operador, :quando)
                        ON CONFLICT (comanda_id, forma, tipo) WHERE comanda_id IS NOT NULL DO NOTHING
                        """)
                .param("id", Uuids.novo())
                .param("sessao", sessao)
                .param("tipo", tipo.name())
                .param("forma", forma.name())
                .param("valor", valor)
                .param("comanda", comanda)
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

    int comandasFechadas(UUID sessao) {
        return jdbc.sql("""
                        SELECT count(DISTINCT comanda_id) FROM financeiro_movimento_caixa
                         WHERE sessao_id = :sessao AND tipo = 'VENDA'
                        """).param("sessao", sessao).query(Integer.class).single();
    }

    void gravarConferencia(UUID sessao, FormaPagamento forma, BigDecimal esperado, BigDecimal contado) {
        jdbc.sql("""
                        INSERT INTO financeiro_conferencia_caixa (sessao_id, forma, esperado, contado, diferenca)
                        VALUES (:sessao, :forma, :esperado, :contado, :diferenca)
                        """)
                .param("sessao", sessao)
                .param("forma", forma.name())
                .param("esperado", esperado)
                .param("contado", contado)
                .param("diferenca", contado.subtract(esperado))
                .update();
    }
}
