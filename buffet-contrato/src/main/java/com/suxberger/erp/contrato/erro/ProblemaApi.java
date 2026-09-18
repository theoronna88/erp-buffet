package com.suxberger.erp.contrato.erro;

import java.util.List;

/**
 * Corpo de toda resposta de erro da API (Problem Details, RFC 9457, com as extensões {@code codigo} e
 * {@code campos}). O terminal lê este formato para decidir o que mostrar ao operador.
 *
 * @param codigo nome de um {@link CodigoErro}; mantido como texto para que um terminal mais antigo não quebre ao
 *     receber um código novo
 * @param campos campos inválidos, só em {@code REQUISICAO_INVALIDA}; vazio nos demais casos
 */
public record ProblemaApi(
        String type,
        String title,
        int status,
        String detail,
        String instance,
        String codigo,
        List<CampoInvalido> campos) {

    public ProblemaApi {
        campos = campos == null ? List.of() : List.copyOf(campos);
    }
}
