package com.suxberger.erp.terminal.navegacao;

import com.suxberger.erp.contrato.acesso.Permissao;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Módulos do menu principal e as permissões que os liberam (seção 11.4 do plano). */
public enum Modulo {
    PESAGEM("Pesagem", List.of(Permissao.OPERAR_BALANCA)),
    CAIXA("Caixa", List.of(Permissao.OPERAR_CAIXA)),
    APROVACOES("Aprovações de caixa", List.of(Permissao.APROVAR_FECHAMENTO_CAIXA)),
    CADASTROS("Cadastros", List.of(Permissao.GERENCIAR_CADASTROS)),
    PRODUCAO("Produção", List.of(Permissao.REGISTRAR_PRODUCAO, Permissao.GERENCIAR_ESTOQUE)),
    ESTOQUE("Estoque", List.of(Permissao.GERENCIAR_ESTOQUE)),
    RELATORIOS("Relatórios", List.of(Permissao.VER_RELATORIOS)),
    OPERADORES("Operadores e papéis", List.of(Permissao.GERENCIAR_OPERADORES, Permissao.GERENCIAR_PAPEIS)),
    TERMINAIS("Terminais e hardware", List.of(Permissao.CONFIGURAR_TERMINAIS));

    private final String titulo;
    private final List<Permissao> permissoes;

    Modulo(String titulo, List<Permissao> permissoes) {
        this.titulo = titulo;
        this.permissoes = permissoes;
    }

    public String titulo() {
        return titulo;
    }

    /** Liberado se o operador tiver qualquer uma das permissões do módulo. */
    public boolean liberadoPara(Set<Permissao> permissoesDoOperador) {
        return !Collections.disjoint(permissoes, permissoesDoOperador);
    }
}
