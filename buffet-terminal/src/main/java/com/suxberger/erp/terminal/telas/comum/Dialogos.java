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
        return pedirContagem(
                "Fechar caixa", "Conte o caixa e informe o valor de cada forma de pagamento.", formas, Map.of());
    }

    /** Contagem por forma, com valores iniciais (a correção do gerente parte da contagem do operador). */
    public static Optional<Map<FormaPagamento, String>> pedirContagem(
            String titulo, String instrucao, List<FormaPagamento> formas, Map<FormaPagamento, String> iniciais) {
        GridPane grade = new GridPane();
        grade.setHgap(8);
        grade.setVgap(8);
        Map<FormaPagamento, TextField> campos = new EnumMap<>(FormaPagamento.class);
        int linha = 0;
        for (FormaPagamento forma : formas) {
            TextField campo = new TextField(iniciais.getOrDefault(forma, ""));
            campo.setPromptText("0,00");
            campos.put(forma, campo);
            grade.addRow(linha++, new Label(com.suxberger.erp.terminal.impressao.Layouts.nomeDaForma(forma)), campo);
        }
        VBox conteudo = new VBox(8, new Label(instrucao), grade);
        return dialogo(titulo, conteudo)
                .showAndWait()
                .filter(ButtonType.OK::equals)
                .map(b -> {
                    Map<FormaPagamento, String> contagem = new EnumMap<>(FormaPagamento.class);
                    campos.forEach((forma, campo) -> contagem.put(forma, campo.getText()));
                    return contagem;
                });
    }

    /**
     * O caixa não bateu: mostra esperado × contado × diferença de cada forma e pede o que aconteceu. Vazio se o
     * operador preferir recontar.
     */
    public static Optional<String> pedirJustificativaDeDivergencia(
            com.suxberger.erp.contrato.financeiro.ConferenciaCaixa conferencia) {
        Label aviso = new Label(
                "O caixa não bateu. Cada forma de pagamento precisa bater: sobra numa não compensa" + " falta noutra.");
        aviso.setWrapText(true);
        aviso.getStyleClass().add("mensagem-erro");
        javafx.scene.control.TextArea justificativa = new javafx.scene.control.TextArea();
        justificativa.setPromptText(
                "Explique o que aconteceu (obrigatório). O fechamento vai para a aprovação do gerente.");
        justificativa.setPrefRowCount(4);
        justificativa.setWrapText(true);
        VBox conteudo =
                new VBox(10, aviso, quadroDaConferencia(conferencia), new Label("O que aconteceu?"), justificativa);
        conteudo.setPrefWidth(560);
        Dialog<ButtonType> dialogo = dialogo("O caixa não bateu", conteudo);
        ((javafx.scene.control.Button) dialogo.getDialogPane().lookupButton(ButtonType.OK))
                .setText("Enviar para o gerente");
        ((javafx.scene.control.Button) dialogo.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Recontar");
        Platform.runLater(justificativa::requestFocus);
        return dialogo.showAndWait()
                .filter(ButtonType.OK::equals)
                .map(b -> justificativa.getText().strip());
    }

    /** Quadro esperado × contado × diferença, destacando as formas que não bateram. */
    public static GridPane quadroDaConferencia(com.suxberger.erp.contrato.financeiro.ConferenciaCaixa conferencia) {
        GridPane quadro = new GridPane();
        quadro.setHgap(18);
        quadro.setVgap(6);
        quadro.getStyleClass().add("quadro-conferencia");
        String[] titulos = {"Forma", "Esperado", "Contado", "Diferença"};
        for (int i = 0; i < titulos.length; i++) {
            Label titulo = new Label(titulos[i]);
            titulo.getStyleClass().add("secao");
            quadro.add(titulo, i, 0);
        }
        int linha = 1;
        for (var item : conferencia.linhas()) {
            Label[] celulas = {
                new Label(com.suxberger.erp.terminal.impressao.Layouts.nomeDaForma(item.forma())),
                new Label(com.suxberger.erp.terminal.ui.Formatos.dinheiro(item.esperado())),
                new Label(com.suxberger.erp.terminal.ui.Formatos.dinheiro(item.contado())),
                new Label(com.suxberger.erp.terminal.ui.Formatos.dinheiro(item.diferenca()))
            };
            for (int i = 0; i < celulas.length; i++) {
                if (!item.bate()) {
                    celulas[i].getStyleClass().add("mensagem-erro");
                }
                quadro.add(celulas[i], i, linha);
            }
            linha++;
        }
        return quadro;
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
