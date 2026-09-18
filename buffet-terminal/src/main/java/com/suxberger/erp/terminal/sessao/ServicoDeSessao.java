package com.suxberger.erp.terminal.sessao;

import com.suxberger.erp.contrato.acesso.Sessao;

/** Operações de sessão no servidor. Bloqueantes: chame fora da thread do JavaFX. */
public interface ServicoDeSessao {

    Sessao entrar(String pin);

    /** Confere se a sessão ainda vale (depois de reconectar). */
    Sessao atual();

    void sair();
}
