package com.suxberger.erp.contrato.acesso;

import java.time.Instant;
import java.util.UUID;

/** Terminal que o técnico pode escolher para "substituir máquina" no pareamento. */
public record TerminalCadastrado(UUID id, String nome, boolean ativo, Instant ultimoContatoEm) {}
