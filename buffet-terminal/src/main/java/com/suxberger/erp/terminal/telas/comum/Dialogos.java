package com.suxberger.erp.terminal.telas.comum;

import com.suxberger.erp.contrato.vendas.FormaPagamento;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javafx.application.Platform;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** Diálogos simples usados pelas telas de operação. */
public final class Dialogos {

    private Dialogos() {}

    /** Autorização de gerente: PIN de quem autoriza; vazio se cancelado. */
    public static Optional<String> pedirPin(String acao) {
        PasswordField pin = new PasswordField();
        pin.setPromptText("PIN do gerente");
        VBox conteudo = new VBox(8, new Label(acao + " exige autorização. Peça a um gerente para digitar o PIN."), pin);
        Dialog<ButtonType> dialogo = dialogo("Autorização de gerente", conteudo);
        Platform.runLater(pin::requestFocus);
        return dialogo.showAndWait()
                .filter(ButtonType.OK::equals)
                .map(b -> pin.getText().strip())
                .filter(p -> !p.isEmpty());
    }

    public record ValorEMotivo(String valor, String motivo) {}

    public static Optional<ValorEMotivo> pedirValorEMotivo(String titulo, String valorInicial) {
        TextField valor = new TextField(valorInicial);
        TextField motivo = new TextField();
        GridPane grade = new GridPane();
        grade.setHgap(8);
        grade.setVgap(8);
        grade.addRow(0, new Label("Valor (R$)"), valor);
        grade.addRow(1, new Label("Motivo"), motivo);
        Platform.runLater(valor::requestFocus);
        return dialogo(titulo, grade)
                .showAndWait()
                .filter(ButtonType.OK::equals)
                .map(b -> new ValorEMotivo(valor.getText(), motivo.getText().strip()))
                .filter(v -> !v.motivo().isEmpty());
    }

    public static Optional<String> pedirMotivo(String titulo) {
        TextField motivo = new TextField();
        Platform.runLater(motivo::requestFocus);
        return dialogo(titulo, new VBox(8, new Label("Motivo (obrigatório)"), motivo))
                .showAndWait()
                .filter(ButtonType.OK::equals)
                .map(b -> motivo.getText().strip())
                .filter(m -> !m.isEmpty());
    }

    /** Contagem do fechamento do caixa: um campo por forma de pagamento. */
    public static Optional<Map<FormaPagamento, String>> pedirContagem(List<FormaPagamento> formas) {
        GridPane grade = new GridPane();
        grade.setHgap(8);
        grade.setVgap(8);
        Map<FormaPagamento, TextField> campos = new EnumMap<>(FormaPagamento.class);
        int linha = 0;
        for (FormaPagamento forma : formas) {
            TextField campo = new TextField();
            campo.setPromptText("0,00");
            campos.put(forma, campo);
            grade.addRow(linha++, new Label(com.suxberger.erp.terminal.impressao.Layouts.nomeDaForma(forma)), campo);
        }
        VBox conteudo = new VBox(8, new Label("Conte o caixa e informe o valor de cada forma de pagamento."), grade);
        return dialogo("Fechar caixa", conteudo)
                .showAndWait()
                .filter(ButtonType.OK::equals)
                .map(b -> {
                    Map<FormaPagamento, String> contagem = new EnumMap<>(FormaPagamento.class);
                    campos.forEach((forma, campo) -> contagem.put(forma, campo.getText()));
                    return contagem;
                });
    }

    private static Dialog<ButtonType> dialogo(String titulo, javafx.scene.Node conteudo) {
        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle(titulo);
        dialogo.setHeaderText(titulo);
        dialogo.getDialogPane().setContent(conteudo);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        return dialogo;
    }
}
