package com.suxberger.erp.contrato.vendas;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Comanda com itens, pagamentos e valores calculados pelo servidor.
 *
 * @param restante quanto falta pagar
 * @param troco troco dos pagamentos em dinheiro
 * @param versao muda a cada alteração (bloqueio otimista)
 */
public record Comanda(
        UUID id,
        int numero,
        StatusComanda status,
        Instant abertaEm,
        Instant fechadaEm,
        List<ItemComanda> itens,
        List<Pagamento> pagamentos,
        BigDecimal subtotal,
        BigDecimal desconto,
        BigDecimal total,
        BigDecimal totalPago,
        BigDecimal restante,
        BigDecimal troco,
        String documentoConsumidor,
        TipoDocumentoFiscal tipoDocumentoFiscal,
        long versao) {}
