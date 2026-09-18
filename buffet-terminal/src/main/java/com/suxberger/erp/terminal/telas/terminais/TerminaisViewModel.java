package com.suxberger.erp.terminal.telas.terminais;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.CodigoPareamento;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Tela "Terminais e hardware" (seção 11.4 do plano): de qualquer máquina, lista os terminais, gera códigos de
 * pareamento, revoga, edita a configuração de hardware e cadastra impressoras.
 */
public class TerminaisViewModel {

    private final ServicoDeTerminais servico;
    private final Tarefas tarefas;
    private final TratamentoDeErros erros;

    private final ObservableList<Terminal> terminais = FXCollections.observableArrayList();
    private final ObservableList<Impressora> impressoras = FXCollections.observableArrayList();
    private final StringProperty mensagem = new SimpleStringProperty("");

    public TerminaisViewModel(ServicoDeTerminais servico, Tarefas tarefas, TratamentoDeErros erros) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.erros = erros;
    }

    public ObservableList<Terminal> terminais() {
        return terminais;
    }

    public ObservableList<Impressora> impressoras() {
        return impressoras;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    public void carregar() {
        tarefas.executar(
                () -> new Listas(servico.terminais(), servico.impressoras(Optional.empty())),
                listas -> {
                    terminais.setAll(listas.terminais());
                    impressoras.setAll(listas.impressoras());
                },
                this::falhou);
    }

    public void gerarCodigo(String nomeTerminal, Optional<UUID> substituir, Consumer<CodigoPareamento> aoGerar) {
        tarefas.executar(() -> servico.gerarCodigo(nomeTerminal, substituir), aoGerar, this::falhou);
    }

    public void revogar(Terminal terminal) {
        tarefas.executar(
                () -> servico.revogar(terminal.id()),
                () -> {
                    mensagem.set("Terminal \"" + terminal.nome() + "\" revogado.");
                    carregar();
                },
                this::falhou);
    }

    /** Impressoras que o terminal pode usar (as de rede e a USB ligada nele), para as listas do formulário. */
    public void impressorasDoTerminal(Terminal terminal, Consumer<List<Impressora>> aoCarregar) {
        tarefas.executar(() -> servico.impressoras(Optional.of(terminal.id())), aoCarregar, this::falhou);
    }

    public void salvarTerminal(Terminal terminal, FormularioDeTerminal formulario, Runnable aoSalvar) {
        AlterarTerminal alteracao;
        try {
            alteracao = formulario.paraAlteracao();
        } catch (IllegalArgumentException e) {
            mensagem.set(e.getMessage());
            return;
        }
        tarefas.executar(
                () -> servico.alterar(terminal.id(), alteracao),
                salvo -> {
                    mensagem.set("Configuração de \"" + salvo.nome() + "\" salva e enviada ao terminal.");
                    aoSalvar.run();
                    carregar();
                },
                this::falhou);
    }

    public void salvarImpressora(FormularioDeImpressora formulario, Runnable aoSalvar) {
        SalvarImpressora dados;
        try {
            dados = formulario.paraSalvar();
        } catch (IllegalArgumentException e) {
            mensagem.set(e.getMessage());
            return;
        }
        tarefas.executar(
                () -> servico.salvarImpressora(formulario.id(), dados),
                salva -> {
                    mensagem.set("Impressora \"" + salva.nome() + "\" salva.");
                    aoSalvar.run();
                    carregar();
                },
                this::falhou);
    }

    public void excluirImpressora(Impressora impressora) {
        tarefas.executar(
                () -> servico.excluirImpressora(impressora.id()),
                () -> {
                    mensagem.set("Impressora \"" + impressora.nome() + "\" excluída.");
                    carregar();
                },
                this::falhou);
    }

    private void falhou(Throwable erro) {
        erros.tratar(erro).ifPresent(mensagem::set);
    }

    private record Listas(List<Terminal> terminais, List<Impressora> impressoras) {}
}
