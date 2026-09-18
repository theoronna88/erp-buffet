package com.suxberger.erp.servidor.plataforma;

import com.suxberger.erp.contrato.erro.CodigoErro;

/**
 * Erro previsto pelas regras de negócio. Vira uma resposta Problem Details com o {@link CodigoErro} informado e o
 * status HTTP dele. Pode ser lançada pelo domínio, que não depende de Spring.
 */
public class ErroNegocioException extends RuntimeException {

    private final CodigoErro codigo;

    public ErroNegocioException(CodigoErro codigo, String mensagem) {
        super(mensagem);
        this.codigo = codigo;
    }

    public CodigoErro codigo() {
        return codigo;
    }
}
