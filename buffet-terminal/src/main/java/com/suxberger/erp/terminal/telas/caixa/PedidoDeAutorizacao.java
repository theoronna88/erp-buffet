package com.suxberger.erp.terminal.telas.caixa;

import java.util.Optional;

/** Diálogo de autorização de gerente (seção 11.4 do plano): PIN de quem autoriza; vazio se cancelado. */
@FunctionalInterface
public interface PedidoDeAutorizacao {

    Optional<String> pedirPin(String acao);
}
