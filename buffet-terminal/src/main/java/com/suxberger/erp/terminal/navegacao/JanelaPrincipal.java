package com.suxberger.erp.terminal.navegacao;

import java.util.Comparator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * Moldura de todas as telas: barra superior (aplicativo, terminal, operador, estado da conexão) e a tela atual no
 * centro. Camadas bloqueantes ficam por cima, na ordem de prioridade: a de reconexão acima da de login.
 */
public class JanelaPrincipal {

    public static final int CAMADA_LOGIN = 10;
    /** Acima do login (nada opera com a licença vencida), abaixo da reconexão. */
    public static final int CAMADA_LICENCA = 15;

    public static final int CAMADA_RECONEXAO = 20;
    /** Por cima de tudo: o terminal está sendo atualizado. */
    public static final int CAMADA_ATUALIZACAO = 30;

    private static final String CHAVE_CAMADA = "camada";

    private final StackPane raiz = new StackPane();
    private final BorderPane moldura = new BorderPane();
    private final Label nomeTerminal = new Label();
    private final Label operador = new Label();
    private final Label estadoConexao = new Label();
    private final Button aviso = new Button();
    private final Button menu = new Button("Menu");
    private final Button trocar = new Button("Trocar operador");
    private final Button sair = new Button("Sair");
    private final BooleanProperty conectado = new SimpleBooleanProperty();

    public JanelaPrincipal() {
        Label titulo = new Label("ERP Buffet");
        titulo.getStyleClass().add("titulo-app");
        nomeTerminal.getStyleClass().add("nome-terminal");
        operador.getStyleClass().add("operador");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        estadoConexao.getStyleClass().add("estado-conexao");
        for (Button botao : new Button[] {menu, trocar, sair}) {
            botao.setFocusTraversable(false);
            botao.setVisible(false);
            botao.managedProperty().bind(botao.visibleProperty());
        }
        aviso.getStyleClass().add("aviso-gerencial");
        aviso.setVisible(false);
        aviso.managedProperty().bind(aviso.visibleProperty());
        aviso.setOnAction(e -> aviso.setVisible(false));
        HBox barra = new HBox(titulo, nomeTerminal, espaco, aviso, operador, menu, trocar, sair, estadoConexao);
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

    /** Operador logado e ações da barra; vazio esconde tudo. */
    public void mostrarOperador(String nome, Runnable aoMenu, Runnable aoTrocar, Runnable aoSair) {
        boolean logado = nome != null;
        operador.setText(logado ? nome : "");
        menu.setOnAction(e -> aoMenu.run());
        trocar.setOnAction(e -> aoTrocar.run());
        sair.setOnAction(e -> aoSair.run());
        menu.setVisible(logado);
        trocar.setVisible(logado);
        sair.setVisible(logado);
    }

    /** Aviso na barra superior (ex.: caixa aguardando aprovação); some ao ser clicado. */
    public void mostrarAviso(String texto) {
        aviso.setText("⚠ " + texto);
        aviso.setVisible(true);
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

    /** Coloca uma camada por cima da tela atual (substitui outra de mesma prioridade). */
    public void mostrarCamada(int prioridade, Node camada) {
        removerCamada(prioridade);
        camada.getProperties().put(CHAVE_CAMADA, prioridade);
        raiz.getChildren().add(camada);
        raiz.getChildren()
                .sort(Comparator.comparingInt(n -> (Integer) n.getProperties().getOrDefault(CHAVE_CAMADA, 0)));
    }

    public void removerCamada(int prioridade) {
        raiz.getChildren()
                .removeIf(n ->
                        Integer.valueOf(prioridade).equals(n.getProperties().get(CHAVE_CAMADA)));
    }

    private void atualizarEstado(boolean conectado) {
        estadoConexao.setText(conectado ? "Conectado" : "Sem conexão");
        estadoConexao.getStyleClass().removeAll("conectado", "desconectado");
        estadoConexao.getStyleClass().add(conectado ? "conectado" : "desconectado");
    }
}
