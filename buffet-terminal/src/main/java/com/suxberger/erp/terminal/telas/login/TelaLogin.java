package com.suxberger.erp.terminal.telas.login;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** Teclado numérico grande para o PIN; aceita também o teclado físico (dígitos, Backspace, Enter). */
public class TelaLogin extends VBox {

    public TelaLogin(LoginViewModel modelo, String titulo) {
        Label rotulo = new Label(titulo);
        rotulo.getStyleClass().add("titulo-tela");

        Label pin = new Label();
        pin.textProperty().bind(modelo.pinMascarado());
        pin.getStyleClass().add("pin");

        Label mensagem = new Label();
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.getStyleClass().add("mensagem-erro");

        GridPane teclado = new GridPane();
        teclado.getStyleClass().add("teclado-numerico");
        teclado.setAlignment(Pos.CENTER);
        String[] teclas = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "Entrar"};
        for (int i = 0; i < teclas.length; i++) {
            String tecla = teclas[i];
            Button botao = new Button(tecla);
            botao.getStyleClass().add("tecla");
            botao.setFocusTraversable(false);
            botao.disableProperty().bind(modelo.ocupadoProperty());
            switch (tecla) {
                case "⌫" -> botao.setOnAction(e -> modelo.apagar());
                case "Entrar" -> {
                    botao.getStyleClass().add("accent");
                    botao.setOnAction(e -> modelo.entrar());
                }
                default -> botao.setOnAction(e -> modelo.teclar(tecla.charAt(0)));
            }
            teclado.add(botao, i % 3, i / 3);
        }

        getChildren().addAll(rotulo, pin, teclado, mensagem);
        setAlignment(Pos.CENTER);
        getStyleClass().add("tela-login");
        setFocusTraversable(true);
        addEventFilter(KeyEvent.KEY_PRESSED, evento -> {
            if (evento.getCode() == KeyCode.ENTER) {
                modelo.entrar();
                evento.consume();
            } else if (evento.getCode() == KeyCode.BACK_SPACE) {
                modelo.apagar();
                evento.consume();
            } else if (evento.getText().length() == 1
                    && Character.isDigit(evento.getText().charAt(0))) {
                modelo.teclar(evento.getText().charAt(0));
                evento.consume();
            }
        });
        sceneProperty().addListener((obs, antes, agora) -> {
            if (agora != null) {
                requestFocus();
            }
        });
    }
}
