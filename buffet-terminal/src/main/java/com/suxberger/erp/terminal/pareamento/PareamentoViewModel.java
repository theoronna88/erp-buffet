package com.suxberger.erp.terminal.pareamento;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.ParearTerminal;
import com.suxberger.erp.contrato.acesso.TerminalCadastrado;
import com.suxberger.erp.terminal.api.ServidorIndisponivelException;
import com.suxberger.erp.terminal.config.ArquivoDeConfiguracao;
import com.suxberger.erp.terminal.config.ConfiguracaoTerminal;
import com.suxberger.erp.terminal.ui.Mensagens;
import com.suxberger.erp.terminal.ui.Tarefas;
import java.net.URI;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Pareamento feito pelo técnico (primeiro uso, ou depois de revogado): endereço do servidor, senha de instalação do
 * restaurante e nome do terminal, ou o terminal existente cuja máquina está sendo substituída. As credenciais
 * recebidas são gravadas no {@code terminal.properties}; ninguém edita o arquivo à mão.
 */
public class PareamentoViewModel {

    private final ServicoDePareamento servico;
    private final Tarefas tarefas;
    private final Path arquivo;
    private final String versaoApp;
    private final Consumer<ConfiguracaoTerminal> aoParear;

    private final StringProperty servidor = new SimpleStringProperty("");
    private final StringProperty senha = new SimpleStringProperty("");
    private final StringProperty nome = new SimpleStringProperty("");
    private final BooleanProperty substituir = new SimpleBooleanProperty();
    private final ObservableList<TerminalCadastrado> terminais = FXCollections.observableArrayList();
    private final ObjectProperty<TerminalCadastrado> terminalSubstituido = new SimpleObjectProperty<>();
    private final StringProperty mensagem = new SimpleStringProperty("");
    private final BooleanProperty ocupado = new SimpleBooleanProperty();

    public PareamentoViewModel(
            ServicoDePareamento servico,
            Tarefas tarefas,
            Path arquivo,
            Optional<URI> servidorAnterior,
            String versaoApp,
            Consumer<ConfiguracaoTerminal> aoParear) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.arquivo = arquivo;
        this.versaoApp = versaoApp;
        this.aoParear = aoParear;
        servidorAnterior.ifPresent(uri -> servidor.set(uri.toString()));
    }

    /** "Substituir um terminal existente": busca a lista (exige a senha). */
    public void buscarTerminais() {
        Optional<URI> endereco = validar();
        if (endereco.isEmpty()) {
            return;
        }
        String digitada = senha.get();
        ocupado.set(true);
        tarefas.executar(
                () -> servico.terminais(endereco.get(), digitada),
                lista -> {
                    ocupado.set(false);
                    terminais.setAll(lista);
                    mensagem.set(lista.isEmpty() ? "Nenhum terminal cadastrado neste servidor." : "");
                },
                this::falhou);
    }

    public void parear() {
        Optional<URI> endereco = validar();
        if (endereco.isEmpty()) {
            return;
        }
        if (substituir.get() && terminalSubstituido.get() == null) {
            mensagem.set("Escolha o terminal que esta máquina vai substituir.");
            return;
        }
        if (!substituir.get() && nome.get().isBlank()) {
            mensagem.set("Informe o nome do terminal (ex.: Caixa 1, Balança).");
            return;
        }
        ParearTerminal pedido = new ParearTerminal(
                senha.get(),
                substituir.get() ? null : nome.get().strip(),
                substituir.get() ? terminalSubstituido.get().id() : null,
                versaoApp);
        ocupado.set(true);
        mensagem.set("Pareando…");
        tarefas.executar(
                () -> {
                    CredenciaisTerminal credenciais = servico.parear(endereco.get(), pedido);
                    ConfiguracaoTerminal configuracao = new ConfiguracaoTerminal(
                            arquivo,
                            endereco.get(),
                            Optional.of(new ConfiguracaoTerminal.Identidade(
                                    credenciais.terminalId(), credenciais.chave())));
                    ArquivoDeConfiguracao.gravar(configuracao);
                    return configuracao;
                },
                configuracao -> {
                    ocupado.set(false);
                    mensagem.set("");
                    senha.set("");
                    aoParear.accept(configuracao);
                },
                this::falhou);
    }

    private Optional<URI> validar() {
        Optional<URI> endereco = endereco(servidor.get());
        if (endereco.isEmpty()) {
            mensagem.set("Informe o nome do servidor, por exemplo BUFFET-SERVIDOR (ou o IP).");
        } else if (senha.get().isBlank()) {
            mensagem.set("Informe a senha de instalação.");
            return Optional.empty();
        }
        return endereco;
    }

    private void falhou(Throwable erro) {
        ocupado.set(false);
        mensagem.set(
                erro instanceof ServidorIndisponivelException
                        ? "Servidor não encontrado nesse endereço. Confira o endereço e a rede."
                        : Mensagens.de(erro));
    }

    static final int PORTA_PADRAO = 8080;

    /**
     * Endereço do servidor como o técnico digitou, de preferência pelo nome da máquina ({@code BUFFET-SERVIDOR}), que
     * continua valendo se o IP mudar. Sem {@code http://} e sem porta, completa com {@code http://} e {@code :8080}.
     */
    static Optional<URI> endereco(String texto) {
        String limpo = texto == null ? "" : texto.strip().replaceAll("/+$", "");
        if (limpo.isEmpty() || limpo.matches("https?:?/*")) {
            return Optional.empty();
        }
        if (!limpo.contains("://")) {
            limpo = "http://" + limpo;
        }
        try {
            URI uri = URI.create(limpo);
            if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null) {
                return Optional.empty();
            }
            int porta = uri.getPort() == -1 ? PORTA_PADRAO : uri.getPort();
            return Optional.of(URI.create(uri.getScheme() + "://" + uri.getHost() + ":" + porta));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public StringProperty servidorProperty() {
        return servidor;
    }

    public StringProperty senhaProperty() {
        return senha;
    }

    public StringProperty nomeProperty() {
        return nome;
    }

    public BooleanProperty substituirProperty() {
        return substituir;
    }

    public ObservableList<TerminalCadastrado> terminais() {
        return terminais;
    }

    public ObjectProperty<TerminalCadastrado> terminalSubstituidoProperty() {
        return terminalSubstituido;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    public BooleanProperty ocupadoProperty() {
        return ocupado;
    }
}
