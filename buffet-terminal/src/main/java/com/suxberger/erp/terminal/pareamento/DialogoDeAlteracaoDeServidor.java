package com.suxberger.erp.terminal.pareamento;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** Diálogo do técnico para trocar o nome ou a porta do servidor, com a senha de instalação. */
public final class DialogoDeAlteracaoDeServidor {

    private DialogoDeAlteracaoDeServidor() {}

    public static void abrir(AlteracaoDeServidorViewModel modelo) {
        TextField endereco = new TextField();
        endereco.textProperty().bindBidirectional(modelo.endereco);
        endereco.setPromptText("BUFFET-SERVIDOR ou BUFFET-SERVIDOR:9090");
        PasswordField senha = new PasswordField();
        senha.textProperty().bindBidirectional(modelo.senha);
        GridPane campos = new GridPane();
        campos.setHgap(12);
        campos.setVgap(8);
        campos.addRow(0, new Label("Nome do servidor (ou IP)"), endereco);
        campos.addRow(1, new Label("Senha de instalação"), senha);
        Label explicacao = new Label("Use quando o nome ou a porta do servidor mudaram. O terminal continua o mesmo"
                + " (não precisa parear de novo) e o aplicativo reinicia.");
        explicacao.setWrapText(true);
        Label mensagem = new Label();
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.setWrapText(true);
        VBox conteudo = new VBox(12, explicacao, campos, mensagem);
        conteudo.setPadding(new Insets(8));
        conteudo.setPrefWidth(480);

        ButtonType alterar = new ButtonType("Alterar", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        Dialog<Void> dialogo = new Dialog<>();
        dialogo.setTitle("Alterar servidor");
        dialogo.setHeaderText("Alterar o servidor deste terminal");
        dialogo.getDialogPane().setContent(conteudo);
        dialogo.getDialogPane().getButtonTypes().addAll(alterar, ButtonType.CANCEL);
        Button botao = (Button) dialogo.getDialogPane().lookupButton(alterar);
        botao.disableProperty().bind(modelo.ocupadoProperty());
        // Não fecha ao clicar: fica aberto mostrando o resultado (o aplicativo reinicia se der certo).
        botao.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            e.consume();
            modelo.alterar();
        });
        dialogo.showAndWait();
    }
}
