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
    CHAVE_IDEMPOTENCIA_REUTILIZADA(422),

    // Acesso
    TERMINAL_NAO_AUTORIZADO(401),
    SESSAO_NECESSARIA(401),
    PIN_INVALIDO(401),
    LOGIN_BLOQUEADO(429),
    AUTORIZACAO_NEGADA(403),
    SENHA_INSTALACAO_INVALIDA(401),
    INSTALACAO_BLOQUEADA(429),
    /** O servidor foi instalado sem senha de instalação: nenhum terminal pode ser pareado. */
    PAREAMENTO_DESATIVADO(422),
    /** A licença não permite mais terminais ativos. */
    LIMITE_DE_TERMINAIS(422),
    PIN_EM_USO(409),
    NOME_EM_USO(409),
    PAPEL_DE_SISTEMA(422),
    PAPEL_EM_USO(409),
    CONFIGURACAO_INVALIDA(422),
    IMPRESSORA_EM_USO(409),

    // Vendas
    COMANDA_NAO_ENCONTRADA(404),
    COMANDA_JA_ABERTA(409),
    /** Conflito de versão: outra operação alterou a comanda; o terminal recarrega e repete. */
    COMANDA_ALTERADA(409),
    COMANDA_NAO_ABERTA(422),
    PRODUTO_INVALIDO(422),
    PESO_ABAIXO_DO_MINIMO(422),
    PAGAMENTO_INVALIDO(422),
    DESCONTO_INVALIDO(422),
    COMANDA_SEM_ITENS(422),
    PAGAMENTO_INSUFICIENTE(422),
    DOCUMENTO_CONSUMIDOR_INVALIDO(422),
    COMANDA_NAO_FECHADA(422),
    /** Invariante 8: só se reabre a comanda na mesma sessão de caixa em que ela foi fechada. */
    REABERTURA_FORA_DA_SESSAO(422),

    // Financeiro
    CAIXA_FECHADO(422),
    CAIXA_JA_ABERTO(409),
    SALDO_INSUFICIENTE(422),
    /** O caixa não bateu em alguma forma de pagamento: é preciso justificar. */
    JUSTIFICATIVA_OBRIGATORIA(422),
    CAIXA_AGUARDANDO_APROVACAO(409),
    /**
     * Há comanda aberta que impede o fechamento do caixa: pagamento lançado nesta sessão e a comanda não fechou, ou
     * este é o último caixa aberto do restaurante e ainda há comanda aberta.
     */
    CAIXA_COM_COMANDA_ABERTA(422),

    // Estoque e produção
    INSUMO_INVALIDO(422),
    FICHA_TECNICA_INVALIDA(422),
    PRODUCAO_INVALIDA(422),

    // Licença
    /** Licença vencida ou ausente: nenhum terminal opera até instalar uma licença válida. */
    LICENCA_VENCIDA(403),
    LICENCA_INVALIDA(422),

    /** Terminal com versão incompatível com a do servidor: precisa ser atualizado. */
    VERSAO_INCOMPATIVEL(426);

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
