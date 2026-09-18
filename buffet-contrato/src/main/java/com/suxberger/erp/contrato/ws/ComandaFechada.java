package com.suxberger.erp.contrato.ws;

import java.util.UUID;

/** Dados de {@code COMANDA_FECHADA}: o número volta a ficar livre. */
public record ComandaFechada(UUID comandaId, int numero) {}
