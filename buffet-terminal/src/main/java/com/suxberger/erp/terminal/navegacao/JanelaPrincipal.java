package com.suxberger.erp.terminal.navegacao;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * Moldura de todas as telas: barra superior (aplicativo, terminal, estado da conexão) e a tela atual no centro.
 * Camadas bloqueantes (reconexão) ficam por cima de tudo.
 */
public class JanelaPrincipal {

    private final StackPane raiz = new StackPane();
    private final BorderPane moldura = new BorderPane();
    private final Label nomeTerminal = new Label();
    private final Label estadoConexao = new Label();
    private final BooleanProperty conectado = new SimpleBooleanProperty();

    public JanelaPrincipal() {
        Label titulo = new Label("ERP Buffet");
        titulo.getStyleClass().add("titulo-app");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        estadoConexao.getStyleClass().add("estado-conexao");
        HBox barra = new HBox(titulo, nomeTerminal, espaco, estadoConexao);
        barra.setAlignment(Pos.CENTER_LEFT);
        barra.getStyleClass().add("barra-superior");
        moldura.setTop(barra);
        raiz.getChildren().add(moldura);

        conectado.addListener((obs, antes, agora) -> atualizarEstado(agora));
        atualizarEstado(false);
    }

    public Region raiz() {
        return raiz;
    }

    public BooleanProperty conectadoProperty() {
        return conectado;
    }

    public void mostrarNomeTerminal(String nome) {
        nomeTerminal.setText(nome);
    }

    public void mostrar(Node tela) {
        moldura.setCenter(tela);
    }

    public void mostrarMensagem(String mensagem) {
        Label rotulo = new Label(mensagem);
        rotulo.getStyleClass().add("mensagem-central");
        rotulo.setWrapText(true);
        mostrar(rotulo);
    }

    /** Coloca uma camada por cima de tudo, bloqueando a tela atual. */
    public void bloquear(Node camada) {
        desbloquear();
        camada.getProperties().put(JanelaPrincipal.class, true);
        raiz.getChildren().add(camada);
    }

    public void desbloquear() {
        raiz.getChildren().removeIf(n -> n.getProperties().containsKey(JanelaPrincipal.class));
    }

    private void atualizarEstado(boolean conectado) {
        estadoConexao.setText(conectado ? "Conectado" : "Sem conexão");
        estadoConexao.getStyleClass().removeAll("conectado", "desconectado");
        estadoConexao.getStyleClass().add(conectado ? "conectado" : "desconectado");
    }
}
