package com.suxberger.erp.terminal.pareamento;

import com.suxberger.erp.contrato.acesso.TerminalCadastrado;
import com.suxberger.erp.terminal.config.ConfiguracaoTerminal;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * Troca o endereço do servidor de um terminal já pareado (o nome ou a porta do servidor mudaram), sem parear de novo.
 * Tarefa do técnico: exige a senha de instalação, conferida no endereço novo, e o terminal precisa estar cadastrado
 * lá (não serve para apontar o terminal para outro sistema).
 */
public class AlteracaoDeServidorViewModel {

    /** Grava a configuração no {@code terminal.properties}. */
    public interface Gravacao {
        void gravar(ConfiguracaoTerminal configuracao) throws IOException;
    }

    public final StringProperty endereco = new SimpleStringProperty("");
    public final StringProperty senha = new SimpleStringProperty("");

    private final ConfiguracaoTerminal atual;
    private final ServicoDePareamento servico;
    private final Tarefas tarefas;
    private final TratamentoDeErros erros;
    private final Gravacao gravacao;
    private final Runnable reiniciar;
    private final StringProperty mensagem = new SimpleStringProperty("");
    private final BooleanProperty ocupado = new SimpleBooleanProperty();

    public AlteracaoDeServidorViewModel(
            ConfiguracaoTerminal atual,
            ServicoDePareamento servico,
            Tarefas tarefas,
            TratamentoDeErros erros,
            Gravacao gravacao,
            Runnable reiniciar) {
        this.atual = atual;
        this.servico = servico;
        this.tarefas = tarefas;
        this.erros = erros;
        this.gravacao = gravacao;
        this.reiniciar = reiniciar;
        endereco.set(atual.servidor().getAuthority());
    }

    public void alterar() {
        Optional<URI> novo = PareamentoViewModel.endereco(endereco.get());
        if (novo.isEmpty()) {
            mensagem.set("Informe o nome do servidor (ou IP), com a porta se não for 8080. Ex.: BUFFET-SERVIDOR");
            return;
        }
        if (senha.get() == null || senha.get().isBlank()) {
            mensagem.set("Informe a senha de instalação.");
            return;
        }
        ConfiguracaoTerminal.Identidade identidade = atual.identidade().orElseThrow();
        ocupado.set(true);
        mensagem.set("Conferindo o servidor " + novo.get().getAuthority() + "…");
        tarefas.executar(
                () -> {
                    List<TerminalCadastrado> terminais = servico.terminais(novo.get(), senha.get());
                    if (terminais.stream().noneMatch(t -> t.id().equals(identidade.terminalId()))) {
                        return false;
                    }
                    try {
                        gravacao.gravar(new ConfiguracaoTerminal(atual.arquivo(), novo.get(), atual.identidade()));
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    return true;
                },
                cadastrado -> {
                    ocupado.set(false);
                    if (cadastrado) {
                        mensagem.set(
                                "Servidor alterado para " + novo.get().getAuthority() + ". Reiniciando o aplicativo…");
                        reiniciar.run();
                    } else {
                        mensagem.set("Este terminal não está cadastrado nesse servidor. Se é outro sistema, o terminal"
                                + " precisa ser pareado de novo.");
                    }
                },
                erro -> {
                    ocupado.set(false);
                    erros.tratar(erro).ifPresent(mensagem::set);
                });
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    public BooleanProperty ocupadoProperty() {
        return ocupado;
    }
}
