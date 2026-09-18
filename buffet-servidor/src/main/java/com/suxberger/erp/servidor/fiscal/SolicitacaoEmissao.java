package com.suxberger.erp.servidor.fiscal;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Pedido de emissão para uma comanda fechada. */
public record SolicitacaoEmissao(
        UUID documentoFiscalId,
        UUID comandaId,
        int numeroComanda,
        TipoDocumentoFiscal tipo,
        String documentoConsumidor,
        BigDecimal total,
        Instant fechadaEm) {}
