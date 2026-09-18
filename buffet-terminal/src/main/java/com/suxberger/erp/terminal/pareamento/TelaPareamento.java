package com.suxberger.erp.terminal.pareamento;

import com.suxberger.erp.contrato.acesso.TerminalCadastrado;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Pareamento pelo técnico: endereço do servidor, senha de instalação e nome (ou terminal a substituir). */
public class TelaPareamento extends VBox {

    public TelaPareamento(PareamentoViewModel modelo) {
        Label titulo = new Label("Instalação do terminal");
        titulo.getStyleClass().add("titulo-tela");
        Label explicacao = new Label(
                "Tela do técnico: informe o nome do servidor (com :PORTA se não for a 8080) e a senha de instalação"
                        + " definida ao instalar o servidor deste restaurante.");
        explicacao.setWrapText(true);

        TextField servidor = new TextField();
        servidor.setPromptText("BUFFET-SERVIDOR");
        servidor.textProperty().bindBidirectional(modelo.servidorProperty());

        PasswordField senha = new PasswordField();
        senha.setPromptText("Senha de instalação");
        senha.textProperty().bindBidirectional(modelo.senhaProperty());

        TextField nome = new TextField();
        nome.setPromptText("Ex.: Caixa 1, Balança");
        nome.textProperty().bindBidirectional(modelo.nomeProperty());
        Label rotuloNome = new Label("Nome do terminal");
        VBox novo = new VBox(6, rotuloNome, nome);
        novo.visibleProperty().bind(modelo.substituirProperty().not());
        novo.managedProperty().bind(novo.visibleProperty());

        CheckBox substituir = new CheckBox("Esta máquina substitui um terminal existente (mantém nome e configuração)");
        substituir.selectedProperty().bindBidirectional(modelo.substituirProperty());
        ComboBox<TerminalCadastrado> terminais = new ComboBox<>(modelo.terminais());
        terminais.setPromptText("Terminal a substituir");
        terminais.setCellFactory(l -> celula());
        terminais.setButtonCell(celula());
        terminais.valueProperty().bindBidirectional(modelo.terminalSubstituidoProperty());
        Button buscar = new Button("Buscar terminais");
        buscar.setOnAction(e -> modelo.buscarTerminais());
        HBox escolha = new HBox(8, terminais, buscar);
        escolha.visibleProperty().bind(modelo.substituirProperty());
        escolha.managedProperty().bind(escolha.visibleProperty());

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
                        new Label("Nome do servidor (ou IP)"),
                        servidor,
                        new Label("Senha de instalação"),
                        senha,
                        substituir,
                        novo,
                        escolha,
                        parear,
                        mensagem);
        setAlignment(Pos.CENTER_LEFT);
        setMaxWidth(560);
        getStyleClass().add("formulario");
    }

    private static ListCell<TerminalCadastrado> celula() {
        return new ListCell<>() {
            @Override
            protected void updateItem(TerminalCadastrado terminal, boolean vazio) {
                super.updateItem(terminal, vazio);
                setText(vazio || terminal == null ? null : terminal.nome() + (terminal.ativo() ? "" : " (revogado)"));
            }
        };
    }
}
