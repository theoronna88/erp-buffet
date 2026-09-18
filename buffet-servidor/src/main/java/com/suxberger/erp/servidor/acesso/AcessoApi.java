package com.suxberger.erp.servidor.acesso;

import com.suxberger.erp.contrato.acesso.Permissao;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Quem está fazendo a requisição atual: terminal, operador logado e autorizador de ação restrita. */
public interface AcessoApi {

    /** Terminal autenticado da requisição. Toda requisição da API tem um. */
    UUID terminalAtual();

    Optional<UUID> operadorAtual();

    Set<Permissao> permissoesAtuais();

    /**
     * Operador que autorizou a ação com o próprio PIN ({@link ExigePermissao#permiteAutorizacao()}); vazio se o
     * operador logado já tinha a permissão.
     */
    Optional<UUID> autorizador();
}
