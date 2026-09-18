package com.suxberger.erp.terminal.navegacao;

import javafx.scene.Node;

/** Tela de um módulo. */
public interface Tela {

    Node raiz();

    /** Depois de reconectar ao servidor: descarta o estado em memória e recarrega (seção 5.4 do plano). */
    default void recarregar() {}

    /** A tela deixou de ser exibida: pare tarefas e ouvintes dela. */
    default void aoSair() {}
}
