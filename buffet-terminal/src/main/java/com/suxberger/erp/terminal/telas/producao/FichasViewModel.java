package com.suxberger.erp.terminal.telas.producao;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.util.List;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** Preparações e fichas técnicas. Quem só lança produção (Cozinha) vê, mas não edita. */
public class FichasViewModel {

    private final ServicoDeProducao servico;
    private final Tarefas tarefas;
    private final TratamentoDeErros erros;
    private final boolean podeEditar;

    private final ObservableList<Preparacao> preparacoes = FXCollections.observableArrayList();
    private final ObservableList<Insumo> insumos = FXCollections.observableArrayList();
    private final StringProperty mensagem = new SimpleStringProperty("");

    public FichasViewModel(ServicoDeProducao servico, Tarefas tarefas, TratamentoDeErros erros, boolean podeEditar) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.erros = erros;
        this.podeEditar = podeEditar;
    }

    public void carregar() {
        tarefas.executar(
                () -> new Dados(servico.preparacoes(), servico.insumos()),
                dados -> {
                    preparacoes.setAll(dados.preparacoes());
                    insumos.setAll(
                            dados.insumos().stream().filter(Insumo::ativo).toList());
                },
                this::falhou);
    }

    public void salvar(FormularioDeFicha formulario) {
        SalvarPreparacao dados;
        try {
            dados = formulario.paraSalvar();
        } catch (IllegalArgumentException e) {
            mensagem.set(e.getMessage());
            return;
        }
        tarefas.executar(
                () -> servico.salvarPreparacao(formulario.id(), dados),
                salva -> {
                    mensagem.set("Preparação \"" + salva.nome() + "\" salva.");
                    carregar();
                },
                this::falhou);
    }

    public boolean podeEditar() {
        return podeEditar;
    }

    private void falhou(Throwable erro) {
        erros.tratar(erro).ifPresent(mensagem::set);
    }

    public ObservableList<Preparacao> preparacoes() {
        return preparacoes;
    }

    public ObservableList<Insumo> insumos() {
        return insumos;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    private record Dados(List<Preparacao> preparacoes, List<Insumo> insumos) {}
}
