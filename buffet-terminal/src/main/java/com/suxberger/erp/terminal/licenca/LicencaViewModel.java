package com.suxberger.erp.terminal.licenca;

import com.suxberger.erp.contrato.licenca.SituacaoLicenca;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Supplier;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * Situação da licença no terminal: consulta ao conectar, quando o servidor avisa e de tempos em tempos. Vencida,
 * bloqueia o terminal até instalar a licença nova (com o PIN do suporte ou da gerência).
 */
public class LicencaViewModel {

    private final ServicoDeLicenca servico;
    private final Tarefas tarefas;
    private final TratamentoDeErros erros;
    private final Supplier<Optional<String>> pedirPin;

    private final ObjectProperty<SituacaoLicenca> situacao = new SimpleObjectProperty<>();
    private final StringProperty mensagem = new SimpleStringProperty("");

    public LicencaViewModel(
            ServicoDeLicenca servico, Tarefas tarefas, TratamentoDeErros erros, Supplier<Optional<String>> pedirPin) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.erros = erros;
        this.pedirPin = pedirPin;
    }

    public void consultar() {
        tarefas.executar(servico::situacao, situacao::set, erro -> {});
    }

    /** Lê o arquivo escolhido e instala, com o PIN de quem pode. */
    public void instalar(Path arquivo) {
        String conteudo;
        try {
            conteudo = Files.readString(arquivo);
        } catch (IOException e) {
            mensagem.set("Não foi possível ler o arquivo: " + e.getMessage());
            return;
        }
        Optional<String> pin = pedirPin.get();
        if (pin.isEmpty()) {
            return;
        }
        mensagem.set("Instalando a licença…");
        tarefas.executar(
                () -> servico.instalar(conteudo, pin),
                nova -> {
                    situacao.set(nova);
                    mensagem.set("Licença instalada: " + nova.restaurante() + ", válida até " + nova.validaAte() + ".");
                },
                erro -> erros.tratar(erro).ifPresent(mensagem::set));
    }

    public ObjectProperty<SituacaoLicenca> situacaoProperty() {
        return situacao;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }
}
