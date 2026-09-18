package com.suxberger.erp.contrato.acesso;

/**
 * Permissões do operador (seção 9.5 do plano). O terminal monta o menu a partir delas; o servidor as confere em toda
 * requisição.
 */
public enum Permissao {
    OPERAR_BALANCA,
    LANCAR_ITEM,
    FECHAR_COMANDA,
    CANCELAR_ITEM,
    DAR_DESCONTO,
    REABRIR_COMANDA,
    CANCELAR_COMANDA,
    OPERAR_CAIXA,
    SANGRIA,
    GERENCIAR_CADASTROS,
    VER_RELATORIOS,
    GERENCIAR_OPERADORES,
    GERENCIAR_PAPEIS,
    CONFIGURAR_TERMINAIS,
    TESTAR_HARDWARE,
    /** Aprovar (ou corrigir) o fechamento de um caixa que não bateu. */
    APROVAR_FECHAMENTO_CAIXA,
    /** Insumos, entradas, inventário e fichas técnicas. */
    GERENCIAR_ESTOQUE,
    /** Lançar a produção do dia e as sobras por cuba. */
    REGISTRAR_PRODUCAO
}
