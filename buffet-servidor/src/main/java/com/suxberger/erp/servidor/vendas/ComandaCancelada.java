package com.suxberger.erp.servidor.vendas;

import java.util.UUID;

/** Evento público: comanda aberta cancelada (nada foi recebido no caixa). */
public record ComandaCancelada(UUID comandaId, int numero, String motivo) {}
