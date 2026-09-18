package com.suxberger.erp.terminal.conexao;

/** O servidor respondeu, mas recusou este terminal (revogado ou chave inválida): tentar de novo não adianta. */
public class ConexaoRecusadaException extends RuntimeException {

    public ConexaoRecusadaException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
