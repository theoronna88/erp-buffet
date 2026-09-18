package com.suxberger.erp.terminal.telas.operadores;

import com.suxberger.erp.contrato.acesso.Permissao;

/** Nome de cada permissão para quem monta os papéis. */
public final class NomesDePermissao {

    private NomesDePermissao() {}

    public static String nome(Permissao permissao) {
        return switch (permissao) {
            case OPERAR_BALANCA -> "Operar a balança";
            case LANCAR_ITEM -> "Lançar itens na comanda";
            case FECHAR_COMANDA -> "Fechar comanda";
            case CANCELAR_ITEM -> "Cancelar item";
            case DAR_DESCONTO -> "Dar desconto";
            case REABRIR_COMANDA -> "Reabrir comanda fechada";
            case CANCELAR_COMANDA -> "Cancelar comanda";
            case OPERAR_CAIXA -> "Operar o caixa";
            case SANGRIA -> "Sangria";
            case GERENCIAR_CADASTROS -> "Cadastros de produtos";
            case VER_RELATORIOS -> "Relatórios";
            case GERENCIAR_OPERADORES -> "Cadastrar operadores";
            case GERENCIAR_PAPEIS -> "Editar papéis";
            case CONFIGURAR_TERMINAIS -> "Terminais e hardware (técnico)";
            case TESTAR_HARDWARE -> "Testar hardware (técnico)";
            case APROVAR_FECHAMENTO_CAIXA -> "Aprovar fechamento de caixa que não bateu";
            case GERENCIAR_ESTOQUE -> "Estoque e fichas técnicas";
            case REGISTRAR_PRODUCAO -> "Lançar produção e sobras";
        };
    }
}
