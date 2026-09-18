package com.suxberger.erp.servidor.acesso.seguranca;

import com.suxberger.erp.contrato.acesso.Permissao;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Principal da requisição autenticada: o terminal e, se houver sessão, o operador e suas permissões efetivas. */
record Identidade(UUID terminalId, Optional<UUID> operadorId, Set<Permissao> permissoes) {

    static Identidade soTerminal(UUID terminalId) {
        return new Identidade(terminalId, Optional.empty(), Set.of());
    }
}
