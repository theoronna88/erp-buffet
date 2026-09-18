package com.suxberger.erp.contrato.ws;

import java.util.UUID;

/** Dados de {@code SESSAO_ENCERRADA}: o operador foi desativado ou alterado; o terminal volta ao login. */
public record SessaoEncerrada(UUID operadorId) {}
