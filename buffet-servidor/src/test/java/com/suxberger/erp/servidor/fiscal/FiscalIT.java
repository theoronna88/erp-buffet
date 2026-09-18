package com.suxberger.erp.servidor.fiscal;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.servidor.suporte.Aguardar;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import com.suxberger.erp.servidor.vendas.ComandaFechada;
import com.suxberger.erp.servidor.vendas.ComandaReaberta;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

@TesteDeIntegracao
class FiscalIT {

    @Autowired
    private ApplicationEventPublisher eventos;

    @Autowired
    private TransactionTemplate transacao;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void cadaComandaFechadaGeraUmDocumentoNaoEmitidoMesmoComEventoRepetido() {
        ComandaFechada evento =
                evento(sessaoDeCaixa(), com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal.NOTA_GRANDE);

        transacao.executeWithoutResult(s -> eventos.publishEvent(evento));
        transacao.executeWithoutResult(s -> eventos.publishEvent(evento));

        Aguardar.ate("documento fiscal registrado", () -> contar(evento.comandaId()) == 1);
        var documento = jdbc.sql(
                        "SELECT tipo, status, documento_consumidor FROM fiscal_documento WHERE comanda_id = :id")
                .param("id", evento.comandaId())
                .query((rs, n) ->
                        List.of(rs.getString("tipo"), rs.getString("status"), rs.getString("documento_consumidor")))
                .single();
        assertThat(documento).containsExactly("NOTA_NFE", "NAO_EMITIDO", "52998224725");
        Aguardar.ate("sem segundo documento", () -> contar(evento.comandaId()) == 1);
    }

    @Test
    void reaberturaCancelaODocumentoDoFechamentoEONovoFechamentoTemOutro() {
        ComandaFechada primeiro = evento(sessaoDeCaixa(), null);
        transacao.executeWithoutResult(s -> eventos.publishEvent(primeiro));
        Aguardar.ate("documento do 1º fechamento", () -> contar(primeiro.comandaId()) == 1);

        transacao.executeWithoutResult(s -> eventos.publishEvent(reaberta(primeiro)));
        Aguardar.ate("documento cancelado", () -> "CANCELADO".equals(status(primeiro.comandaId(), 1)));

        ComandaFechada segundo = new ComandaFechada(
                primeiro.comandaId(),
                primeiro.numero(),
                2,
                primeiro.terminalId(),
                primeiro.operadorId(),
                primeiro.sessaoCaixaId(),
                Instant.now(),
                primeiro.total(),
                BigDecimal.ZERO,
                primeiro.recebimentos(),
                null,
                null);
        transacao.executeWithoutResult(s -> eventos.publishEvent(segundo));
        Aguardar.ate("documento do 2º fechamento", () -> "NAO_EMITIDO".equals(status(primeiro.comandaId(), 2)));
        assertThat(status(primeiro.comandaId(), 1)).isEqualTo("CANCELADO");
    }

    @Test
    void reaberturaQueChegaAntesDoFechamentoImpedeAEmissao() {
        ComandaFechada fechamento = evento(sessaoDeCaixa(), null);

        transacao.executeWithoutResult(s -> eventos.publishEvent(reaberta(fechamento)));
        Aguardar.ate("documento cancelado", () -> "CANCELADO".equals(status(fechamento.comandaId(), 1)));
        transacao.executeWithoutResult(s -> eventos.publishEvent(fechamento));

        Aguardar.ate(
                "continua um só, cancelado",
                () -> contar(fechamento.comandaId()) == 1 && "CANCELADO".equals(status(fechamento.comandaId(), 1)));
    }

    private static ComandaReaberta reaberta(ComandaFechada fechada) {
        return new ComandaReaberta(
                fechada.comandaId(),
                fechada.numero(),
                fechada.fechamento(),
                fechada.sessaoCaixaId(),
                fechada.operadorId(),
                Instant.now(),
                fechada.total(),
                fechada.recebimentos(),
                "Forma de pagamento errada");
    }

    private String status(UUID comanda, int fechamento) {
        return jdbc.sql("SELECT status FROM fiscal_documento WHERE comanda_id = :id AND fechamento = :f")
                .param("id", comanda)
                .param("f", fechamento)
                .query(String.class)
                .optional()
                .orElse(null);
    }

    private long contar(UUID comanda) {
        return jdbc.sql("SELECT count(*) FROM fiscal_documento WHERE comanda_id = :id")
                .param("id", comanda)
                .query(Long.class)
                .single();
    }

    /** Sessão de caixa real: o evento também é consumido pelo financeiro, que grava o recebimento nela. */
    private UUID sessaoDeCaixa() {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                        INSERT INTO financeiro_sessao_caixa (id, terminal_id, operador_id, status, aberta_em, fundo_troco,
                            versao, criado_em, atualizado_em)
                        VALUES (:id, gen_random_uuid(), gen_random_uuid(), 'FECHADA', now(), 0, 0, now(), now())
                        """).param("id", id).update();
        return id;
    }

    private static ComandaFechada evento(UUID sessao, com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal tipo) {
        return new ComandaFechada(
                UUID.randomUUID(),
                77,
                1,
                UUID.randomUUID(),
                UUID.randomUUID(),
                sessao,
                Instant.now(),
                new BigDecimal("44.85"),
                BigDecimal.ZERO,
                List.of(new ComandaFechada.Recebimento(FormaPagamento.PIX, new BigDecimal("44.85"))),
                "52998224725",
                tipo);
    }
}
