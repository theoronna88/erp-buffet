package com.suxberger.erp.contrato.acesso;

import java.util.Set;
import java.util.UUID;

public record Operador(UUID id, String nome, boolean ativo, Set<UUID> papeis) {}
