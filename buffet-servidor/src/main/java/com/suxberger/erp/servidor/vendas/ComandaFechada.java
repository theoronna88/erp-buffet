package com.suxberger.erp.servidor.vendas;

import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Evento público: comanda fechada no caixa. Consumido pelo financeiro (recebimentos na sessão de caixa) e pelo
 * fiscal (emissão). {@code fechamento} numera os fechamentos da mesma comanda (reaberta e fechada de novo). Publicado pelo registro de eventos do Spring Modulith: não se perde se o servidor cair.
 */
public record ComandaFechada(
        UUID comandaId,
        int numero,
        int fechamento,
        UUID terminalId,
        UUID operadorId,
        UUID sessaoCaixaId,
        Instant fechadaEm,
        BigDecimal total,
        BigDecimal troco,
        List<Recebimento> recebimentos,
        String documentoConsumidor,
        TipoDocumentoFiscal tipoDocumentoFiscal) {

    /** Valor abatido da conta por forma de pagamento (em dinheiro, sem o troco). */
    public record Recebimento(FormaPagamento forma, BigDecimal valor) {}
}
