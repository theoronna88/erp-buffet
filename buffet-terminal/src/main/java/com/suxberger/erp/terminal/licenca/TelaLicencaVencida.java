package com.suxberger.erp.terminal.licenca;

import java.io.File;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/** Bloqueio por licença vencida ou ausente: cobre o terminal inteiro, com a instalação da licença nova. */
public class TelaLicencaVencida extends VBox {

    public TelaLicencaVencida(LicencaViewModel modelo) {
        Label titulo = new Label("Sistema bloqueado: licença");
        titulo.getStyleClass().add("titulo");
        Label motivo = new Label();
        motivo.textProperty()
                .bind(javafx.beans.binding.Bindings.createStringBinding(
                        () -> modelo.situacaoProperty().get() == null
                                ? ""
                                : modelo.situacaoProperty().get().mensagem(),
                        modelo.situacaoProperty()));
        motivo.setWrapText(true);
        motivo.getStyleClass().add("detalhe");
        Button instalar = new Button("Instalar licença…");
        instalar.getStyleClass().add("accent");
        instalar.setOnAction(e -> {
            FileChooser escolha = new FileChooser();
            escolha.setTitle("Arquivo de licença do ERP Buffet");
            escolha.getExtensionFilters().add(new FileChooser.ExtensionFilter("Licença do ERP Buffet", "*.lic"));
            File arquivo = escolha.showOpenDialog(getScene().getWindow());
            if (arquivo != null) {
                modelo.instalar(arquivo.toPath());
            }
        });
        Label mensagem = new Label();
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.setWrapText(true);
        getChildren().addAll(titulo, motivo, instalar, mensagem);
        setAlignment(Pos.CENTER);
        setSpacing(20);
        setMaxWidth(Double.MAX_VALUE);
        getStyleClass().add("bloqueio");
    }
}
