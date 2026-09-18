package com.suxberger.erp.terminal.pareamento;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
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
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * Primeiro uso (ou depois de revogado): endereço do servidor e código de pareamento gerado na gerência. As
 * credenciais recebidas são gravadas no {@code terminal.properties}; ninguém edita o arquivo à mão.
 */
public class PareamentoViewModel {

    private final ServicoDePareamento servico;
    private final Tarefas tarefas;
    private final Path arquivo;
    private final String versaoApp;
    private final Consumer<ConfiguracaoTerminal> aoParear;

    private final StringProperty servidor = new SimpleStringProperty("http://");
    private final StringProperty codigo = new SimpleStringProperty("");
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

    public StringProperty servidorProperty() {
        return servidor;
    }

    public StringProperty codigoProperty() {
        return codigo;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    public BooleanProperty ocupadoProperty() {
        return ocupado;
    }

    public void parear() {
        Optional<URI> endereco = endereco(servidor.get());
        if (endereco.isEmpty()) {
            mensagem.set("Informe o endereço do servidor, por exemplo http://192.168.0.10:8080");
            return;
        }
        if (codigo.get().isBlank()) {
            mensagem.set("Informe o código de pareamento gerado na gerência.");
            return;
        }
        ocupado.set(true);
        mensagem.set("Pareando…");
        String digitado = codigo.get();
        tarefas.executar(
                () -> {
                    CredenciaisTerminal credenciais = servico.usar(endereco.get(), digitado, versaoApp);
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
                    aoParear.accept(configuracao);
                },
                erro -> {
                    ocupado.set(false);
                    mensagem.set(
                            erro instanceof ServidorIndisponivelException
                                    ? "Servidor não encontrado nesse endereço. Confira o endereço e a rede."
                                    : Mensagens.de(erro));
                });
    }

    static Optional<URI> endereco(String texto) {
        try {
            URI uri = URI.create(texto.strip().replaceAll("/+$", ""));
            return ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) && uri.getHost() != null
                    ? Optional.of(uri)
                    : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
