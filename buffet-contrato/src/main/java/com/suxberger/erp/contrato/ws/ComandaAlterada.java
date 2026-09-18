package com.suxberger.erp.contrato.ws;

import java.util.UUID;

/** Dados de {@code COMANDA_ALTERADA} e {@code COMANDA_FECHADA}: o terminal busca a comanda por REST. */
public record ComandaAlterada(UUID comandaId, int numero) {}
