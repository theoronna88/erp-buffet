package com.suxberger.erp.terminal.telas.operadores;

import com.suxberger.erp.contrato.acesso.Operador;
import com.suxberger.erp.contrato.acesso.Papel;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.SalvarOperador;
import com.suxberger.erp.contrato.acesso.SalvarPapel;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Operadores e papéis (seção 9.5 do plano). O servidor recusa conceder permissões que o operador logado não tem; a
 * tela só antecipa essa regra, desabilitando o que ele não pode conceder.
 */
public class OperadoresViewModel {

    private final ServicoDeOperadores servico;
    private final Tarefas tarefas;
    private final TratamentoDeErros erros;
    private final Predicate<Permissao> tenho;

    private final ObservableList<Operador> operadores = FXCollections.observableArrayList();
    private final ObservableList<Papel> papeis = FXCollections.observableArrayList();
    private final StringProperty mensagem = new SimpleStringProperty("");

    public OperadoresViewModel(
            ServicoDeOperadores servico, Tarefas tarefas, TratamentoDeErros erros, Predicate<Permissao> tenho) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.erros = erros;
        this.tenho = tenho;
    }

    public void carregar() {
        tarefas.executar(
                () -> new Dados(
                        tenho.test(Permissao.GERENCIAR_OPERADORES) ? servico.operadores() : List.of(),
                        servico.papeis()),
                dados -> {
                    operadores.setAll(dados.operadores());
                    papeis.setAll(dados.papeis());
                },
                this::falhou);
    }

    public boolean podeEditarPapeis() {
        return tenho.test(Permissao.GERENCIAR_PAPEIS);
    }

    public boolean podeCadastrarOperadores() {
        return tenho.test(Permissao.GERENCIAR_OPERADORES);
    }

    public boolean podeConceder(Permissao permissao) {
        return tenho.test(permissao);
    }

    /** Papel que o operador logado pode atribuir ou editar: todas as permissões dele estão ao seu alcance. */
    public boolean podeConceder(Papel papel) {
        return papel.permissoes().stream().allMatch(tenho);
    }

    /** Operador que o logado pode alterar: não tem papel acima do dele. */
    public boolean podeAlterar(Operador operador) {
        return papeis.stream().filter(p -> operador.papeis().contains(p.id())).allMatch(this::podeConceder);
    }

    public void salvarOperador(Optional<UUID> id, String nome, String pin, boolean ativo, Set<UUID> papeisEscolhidos) {
        if (nome == null || nome.isBlank()) {
            mensagem.set("Informe o nome do operador.");
            return;
        }
        String pinLimpo = pin == null || pin.isBlank() ? null : pin.strip();
        if (pinLimpo == null && id.isEmpty()) {
            mensagem.set("Informe o PIN do novo operador.");
            return;
        }
        if (pinLimpo != null && !pinLimpo.matches("\\d{4,6}")) {
            mensagem.set("O PIN deve ter de 4 a 6 dígitos.");
            return;
        }
        if (papeisEscolhidos.isEmpty()) {
            mensagem.set("Escolha ao menos um papel.");
            return;
        }
        SalvarOperador dados = new SalvarOperador(nome.strip(), pinLimpo, ativo, Set.copyOf(papeisEscolhidos));
        tarefas.executar(
                () -> servico.salvarOperador(id, dados),
                salvo -> {
                    mensagem.set("Operador \"" + salvo.nome() + "\" salvo.");
                    carregar();
                },
                this::falhou);
    }

    public void salvarPapel(Optional<UUID> id, String nome, Set<Permissao> permissoes) {
        if (nome == null || nome.isBlank()) {
            mensagem.set("Informe o nome do papel.");
            return;
        }
        SalvarPapel dados = new SalvarPapel(nome.strip(), Set.copyOf(permissoes));
        tarefas.executar(
                () -> servico.salvarPapel(id, dados),
                salvo -> {
                    mensagem.set("Papel \"" + salvo.nome() + "\" salvo.");
                    carregar();
                },
                this::falhou);
    }

    public void excluirPapel(Papel papel) {
        tarefas.executar(
                () -> {
                    servico.excluirPapel(papel.id());
                    return papel;
                },
                excluido -> {
                    mensagem.set("Papel \"" + excluido.nome() + "\" excluído.");
                    carregar();
                },
                this::falhou);
    }

    public String nomesDosPapeis(Operador operador) {
        return papeis.stream()
                .filter(p -> operador.papeis().contains(p.id()))
                .map(Papel::nome)
                .sorted()
                .collect(Collectors.joining(", "));
    }

    private void falhou(Throwable erro) {
        erros.tratar(erro).ifPresent(mensagem::set);
    }

    public ObservableList<Operador> operadores() {
        return operadores;
    }

    public ObservableList<Papel> papeis() {
        return papeis;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    private record Dados(List<Operador> operadores, List<Papel> papeis) {}
}
