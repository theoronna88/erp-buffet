package com.suxberger.erp.servidor.vendas.aplicacao;

import java.util.UUID;

/** Evento interno: a comanda mudou (aberta, item lançado); os terminais são avisados depois do commit. */
public record ComandaAlteradaInterna(UUID comandaId, int numero) {}
