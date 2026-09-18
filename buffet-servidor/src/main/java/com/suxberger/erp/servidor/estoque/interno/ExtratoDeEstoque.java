package com.suxberger.erp.servidor.estoque.interno;

import com.suxberger.erp.contrato.estoque.TipoMovimentoEstoque;
import com.suxberger.erp.servidor.plataforma.Uuids;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Extrato dos insumos: somente inclusão. */
@Component
class ExtratoDeEstoque {

    record Linha(
            UUID id,
            TipoMovimentoEstoque tipo,
            BigDecimal quantidade,
            BigDecimal valor,
            BigDecimal saldoApos,
            BigDecimal custoMedioApos,
            String descricao,
            UUID operadorId,
            Instant registradoEm) {}

    private final JdbcClient jdbc;

    ExtratoDeEstoque(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return 0 se a baixa desta referência já foi feita para o insumo */
    int registrar(
            Insumo insumo,
            TipoMovimentoEstoque tipo,
            BigDecimal quantidade,
            BigDecimal valor,
            String descricao,
            UUID referencia,
            UUID operador,
            Instant quando) {
        return jdbc.sql("""
                        INSERT INTO estoque_movimento (id, insumo_id, tipo, quantidade, valor, saldo_apos,
                            custo_medio_apos, descricao, referencia_id, operador_id, registrado_em)
                        VALUES (:id, :insumo, :tipo, :quantidade, :valor, :saldo, :custo, :descricao, :referencia,
                            :operador, :quando)
                        ON CONFLICT (referencia_id, insumo_id) WHERE tipo = 'PRODUCAO' DO NOTHING
                        """)
                .param("id", Uuids.novo())
                .param("insumo", insumo.getId())
                .param("tipo", tipo.name())
                .param("quantidade", quantidade)
                .param("valor", valor)
                .param("saldo", insumo.getSaldo())
                .param("custo", insumo.getCustoMedio())
                .param("descricao", descricao)
                .param("referencia", referencia)
                .param("operador", operador)
                .param("quando", Timestamp.from(quando))
                .update();
    }

    record DaReferencia(UUID insumo, TipoMovimentoEstoque tipo, BigDecimal quantidade, BigDecimal valor) {}

    List<DaReferencia> daReferencia(UUID referencia) {
        return jdbc.sql("""
                        SELECT insumo_id, tipo, quantidade, valor FROM estoque_movimento
                         WHERE referencia_id = :referencia ORDER BY registrado_em, id
                        """)
                .param("referencia", referencia)
                .query((rs, n) -> new DaReferencia(
                        rs.getObject("insumo_id", UUID.class),
                        TipoMovimentoEstoque.valueOf(rs.getString("tipo")),
                        rs.getBigDecimal("quantidade"),
                        rs.getBigDecimal("valor")))
                .list();
    }

    boolean existem(UUID insumo) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM estoque_movimento WHERE insumo_id = :id)")
                .param("id", insumo)
                .query(Boolean.class)
                .single();
    }

    List<Linha> recentes(UUID insumo, int limite) {
        return jdbc.sql("""
                        SELECT * FROM estoque_movimento WHERE insumo_id = :id
                         ORDER BY registrado_em DESC, id DESC LIMIT :limite
                        """)
                .param("id", insumo)
                .param("limite", limite)
                .query((rs, n) -> new Linha(
                        rs.getObject("id", UUID.class),
                        TipoMovimentoEstoque.valueOf(rs.getString("tipo")),
                        rs.getBigDecimal("quantidade"),
                        rs.getBigDecimal("valor"),
                        rs.getBigDecimal("saldo_apos"),
                        rs.getBigDecimal("custo_medio_apos"),
                        rs.getString("descricao"),
                        rs.getObject("operador_id", UUID.class),
                        rs.getTimestamp("registrado_em").toInstant()))
                .list();
    }
}
