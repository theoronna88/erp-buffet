package com.suxberger.erp.contrato.erro;

/**
 * Códigos de erro estáveis da API, enviados no campo {@code codigo} das respostas de erro (Problem Details, RFC
 * 9457). O terminal traduz cada código em mensagem ao operador; nunca mude o nome de um código existente.
 *
 * <p>Os códigos genéricos vêm primeiro: {@link #paraStatus(int)} escolhe o primeiro código com o status pedido.
 * Códigos específicos de módulo (por exemplo {@code COMANDA_ALTERADA}) entram depois deles.
 */
public enum CodigoErro {
    REQUISICAO_INVALIDA(400),
    NAO_AUTENTICADO(401),
    SEM_PERMISSAO(403),
    RECURSO_NAO_ENCONTRADO(404),
    METODO_NAO_SUPORTADO(405),
    REGISTRO_ALTERADO(409),
    REGRA_DE_NEGOCIO(422),
    ERRO_INTERNO(500),

    // Idempotência (plataforma)
    CHAVE_IDEMPOTENCIA_AUSENTE(400),
    CHAVE_IDEMPOTENCIA_REUTILIZADA(422);

    private final int statusHttp;

    CodigoErro(int statusHttp) {
        this.statusHttp = statusHttp;
    }

    public int statusHttp() {
        return statusHttp;
    }

    /** Código genérico para um status HTTP sem código específico (erros do próprio framework). */
    public static CodigoErro paraStatus(int statusHttp) {
        for (CodigoErro codigo : values()) {
            if (codigo.statusHttp == statusHttp) {
                return codigo;
            }
        }
        return statusHttp >= 500 ? ERRO_INTERNO : REQUISICAO_INVALIDA;
    }
}
