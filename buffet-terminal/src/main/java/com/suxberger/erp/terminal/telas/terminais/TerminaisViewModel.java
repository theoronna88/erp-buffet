package com.suxberger.erp.terminal.telas.terminais;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.contrato.hardware.StatusTesteHardware;
import com.suxberger.erp.contrato.hardware.TesteHardware;
import com.suxberger.erp.contrato.hardware.TipoTesteHardware;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Tela "Terminais e hardware" (seção 11.4 do plano), do técnico: de qualquer máquina, lista os terminais, revoga,
 * edita a configuração de hardware e cadastra impressoras. O pareamento é feito no próprio terminal, com a senha de
 * instalação.
 */
public class TerminaisViewModel {

    private final ServicoDeTerminais servico;
    private final Tarefas tarefas;
    private final TratamentoDeErros erros;

    private final ObservableList<Terminal> terminais = FXCollections.observableArrayList();
    private final ObservableList<Impressora> impressoras = FXCollections.observableArrayList();
    private final StringProperty mensagem = new SimpleStringProperty("");

    /** Intervalo entre as consultas do resultado de um teste remoto, e quantas no máximo. */
    static final Duration INTERVALO_DO_TESTE = Duration.ofMillis(500);

    static final int CONSULTAS_DO_TESTE = 50;

    private final Consumer<Duration> esperar;

    public TerminaisViewModel(ServicoDeTerminais servico, Tarefas tarefas, TratamentoDeErros erros) {
        this(servico, tarefas, erros, TerminaisViewModel::dormir);
    }

    TerminaisViewModel(
            ServicoDeTerminais servico, Tarefas tarefas, TratamentoDeErros erros, Consumer<Duration> esperar) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.erros = erros;
        this.esperar = esperar;
    }

    /**
     * Pede ao terminal um teste de hardware e acompanha até a resposta (ou até o servidor dar o teste por sem
     * resposta). O resultado aparece na mensagem da tela.
     */
    public void testar(Terminal terminal, TipoTesteHardware tipo) {
        mensagem.set("Teste enviado a \"" + terminal.nome() + "\"; aguardando o terminal…");
        tarefas.executar(
                () -> {
                    TesteHardware teste = servico.solicitarTeste(terminal.id(), tipo);
                    for (int i = 0; i < CONSULTAS_DO_TESTE && teste.status() == StatusTesteHardware.SOLICITADO; i++) {
                        esperar.accept(INTERVALO_DO_TESTE);
                        teste = servico.consultarTeste(terminal.id(), teste.id());
                    }
                    return teste;
                },
                teste -> mensagem.set(terminal.nome() + " — " + descricao(teste)),
                this::falhou);
    }

    static String descricao(TesteHardware teste) {
        return switch (teste.status()) {
            case OK -> "ok: " + teste.resultado();
            case FALHOU -> "falhou: " + teste.resultado();
            case SEM_RESPOSTA, SOLICITADO -> "o terminal não respondeu (desligado, sem rede ou aplicativo fechado).";
        };
    }

    private static void dormir(Duration duracao) {
        try {
            Thread.sleep(duracao);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrompido", e);
        }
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
