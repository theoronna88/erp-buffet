package com.suxberger.erp.contrato.acesso;

import java.time.Instant;
import java.util.Set;

/**
 * Sessão do operador no terminal. O terminal envia o {@code token} em {@code Authorization: Bearer}; as
 * {@code permissoes} efetivas (união dos papéis) decidem o menu.
 *
 * @param token só presente na resposta do login
 */
public record Sessao(String token, Instant expiraEm, OperadorResumo operador, Set<Permissao> permissoes) {}
