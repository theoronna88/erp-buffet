package com.suxberger.erp.terminal.conexao;

public enum EstadoConexao {
    /** Primeira conexão, ao abrir o aplicativo. */
    CONECTANDO,
    CONECTADO,
    /** A conexão caiu; tentando de novo com a tela bloqueada. */
    RECONECTANDO
}
