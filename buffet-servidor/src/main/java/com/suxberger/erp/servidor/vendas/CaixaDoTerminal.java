package com.suxberger.erp.servidor.vendas;

import java.util.Optional;
import java.util.UUID;

/**
 * Porta: sessão de caixa aberta num terminal. Fechar comanda exige uma (seção 10.4 do plano). Implementada pelo
 * módulo {@code financeiro}, que depende de vendas (e não o contrário): assim não há ciclo entre os módulos.
 */
public interface CaixaDoTerminal {

    Optional<UUID> sessaoAberta(UUID terminalId);
}
