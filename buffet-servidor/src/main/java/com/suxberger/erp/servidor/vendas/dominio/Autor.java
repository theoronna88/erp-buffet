package com.suxberger.erp.servidor.vendas.dominio;

import java.util.UUID;

/** Quem fez a operação: operador logado e terminal. */
public record Autor(UUID operadorId, UUID terminalId) {}
