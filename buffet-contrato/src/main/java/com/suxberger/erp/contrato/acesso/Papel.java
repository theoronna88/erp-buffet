package com.suxberger.erp.contrato.acesso;

import java.util.Set;
import java.util.UUID;

/** Pacote nomeado de permissões. Papéis de sistema (Balança, Caixa, Gerente, Suporte) podem ser editados, não excluídos. */
public record Papel(UUID id, String nome, Set<Permissao> permissoes, boolean deSistema) {}
