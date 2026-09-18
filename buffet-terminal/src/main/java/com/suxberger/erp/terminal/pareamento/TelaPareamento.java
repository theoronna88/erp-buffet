package com.suxberger.erp.terminal.pareamento;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

public class TelaPareamento extends VBox {

    public TelaPareamento(PareamentoViewModel modelo) {
        Label titulo = new Label("Parear este terminal");
        titulo.getStyleClass().add("titulo-tela");
        Label explicacao =
                new Label("Na gerência, em Terminais e hardware, gere um código de pareamento e digite-o aqui.");
        explicacao.setWrapText(true);

        TextField servidor = new TextField();
        servidor.setPromptText("http://192.168.0.10:8080");
        servidor.textProperty().bindBidirectional(modelo.servidorProperty());

        TextField codigo = new TextField();
        codigo.setPromptText("Código de pareamento");
        codigo.textProperty().bindBidirectional(modelo.codigoProperty());
        codigo.setOnAction(e -> modelo.parear());

        Button parear = new Button("Parear");
        parear.getStyleClass().addAll("accent", "botao-grande");
        parear.disableProperty().bind(modelo.ocupadoProperty());
        parear.setOnAction(e -> modelo.parear());

        Label mensagem = new Label();
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.setWrapText(true);
        mensagem.getStyleClass().add("mensagem-erro");

        getChildren()
                .addAll(
                        titulo,
                        explicacao,
                        new Label("Endereço do servidor"),
                        servidor,
                        new Label("Código de pareamento"),
                        codigo,
                        parear,
                        mensagem);
        setAlignment(Pos.CENTER_LEFT);
        setMaxWidth(560);
        getStyleClass().add("formulario");
    }
}
