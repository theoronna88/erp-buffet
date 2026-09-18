package com.suxberger.erp.servidor.vendas;

import java.util.UUID;

/** Evento público: item lançado na comanda (pesagem ou unitário). */
public record ItemLancado(UUID comandaId, int numero, UUID itemId) {}
