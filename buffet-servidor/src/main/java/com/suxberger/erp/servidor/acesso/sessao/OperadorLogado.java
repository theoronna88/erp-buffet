package com.suxberger.erp.servidor.acesso.sessao;

import com.suxberger.erp.contrato.acesso.Permissao;
import java.util.Set;
import java.util.UUID;

/** Resultado da validação do token: quem está logado e com que permissões efetivas. */
public record OperadorLogado(UUID operadorId, String nome, Set<Permissao> permissoes) {}
