package com.suxberger.erp.terminal.telas.login;

import com.suxberger.erp.contrato.acesso.Sessao;
import com.suxberger.erp.terminal.sessao.ServicoDeSessao;
import com.suxberger.erp.terminal.sessao.SessaoOperador;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.util.function.Consumer;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.StringBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/** Login por PIN (teclado numérico grande). Também serve para desbloquear e para a troca rápida de operador. */
public class LoginViewModel {

    static final int TAMANHO_MAXIMO = 6;
    static final int TAMANHO_MINIMO = 4;

    private final ServicoDeSessao servico;
    private final SessaoOperador sessao;
    private final Tarefas tarefas;
    private final TratamentoDeErros erros;
    private final Consumer<Sessao> aoEntrar;

    private final StringProperty pin = new SimpleStringProperty("");
    private final StringProperty mensagem = new SimpleStringProperty("");
    private final BooleanProperty ocupado = new SimpleBooleanProperty();
    private final StringBinding pinMascarado =
            Bindings.createStringBinding(() -> "●".repeat(pin.get().length()), pin);

    public LoginViewModel(
            ServicoDeSessao servico,
            SessaoOperador sessao,
            Tarefas tarefas,
            TratamentoDeErros erros,
            Consumer<Sessao> aoEntrar) {
        this.servico = servico;
        this.sessao = sessao;
        this.tarefas = tarefas;
        this.erros = erros;
        this.aoEntrar = aoEntrar;
    }

    public StringBinding pinMascarado() {
        return pinMascarado;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    public BooleanProperty ocupadoProperty() {
        return ocupado;
    }

    String pin() {
        return pin.get();
    }

    public void teclar(char digito) {
        if (Character.isDigit(digito) && pin.get().length() < TAMANHO_MAXIMO && !ocupado.get()) {
            pin.set(pin.get() + digito);
            mensagem.set("");
        }
    }

    public void apagar() {
        if (!pin.get().isEmpty()) {
            pin.set(pin.get().substring(0, pin.get().length() - 1));
        }
    }

    public void limpar() {
        pin.set("");
    }

    public void entrar() {
        if (ocupado.get()) {
            return;
        }
        String digitado = pin.get();
        if (digitado.length() < TAMANHO_MINIMO) {
            mensagem.set("O PIN tem de 4 a 6 dígitos.");
            return;
        }
        ocupado.set(true);
        tarefas.executar(
                () -> servico.entrar(digitado),
                nova -> {
                    ocupado.set(false);
                    limpar();
                    mensagem.set("");
                    sessao.iniciar(nova);
                    aoEntrar.accept(nova);
                },
                erro -> {
                    ocupado.set(false);
                    limpar();
                    erros.tratar(erro).ifPresent(mensagem::set);
                });
    }
}
