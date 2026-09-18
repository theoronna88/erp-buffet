package com.suxberger.erp.terminal.telas.balanca;

import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.terminal.navegacao.Tela;
import com.suxberger.erp.terminal.ui.Formatos;
import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Tela de pesagem: comanda (foco fixo para o leitor), peso ao vivo, itens unitários e últimos lançamentos. */
public class TelaBalanca implements Tela {

    private final BalancaViewModel modelo;
    private final List<Runnable> aoSair = new ArrayList<>();
    private final Runnable aoRecarregar;
    private final BorderPane raiz = new BorderPane();
    private final TextField campoComanda = new TextField();

    public TelaBalanca(BalancaViewModel modelo, Runnable aoRecarregar) {
        this.modelo = modelo;
        this.aoRecarregar = aoRecarregar;
        raiz.getStyleClass().add("tela-balanca");
        raiz.setTop(topo());
        raiz.setCenter(centro());
        raiz.setRight(unitarios());
        raiz.setBottom(rodape());
        // Foco permanente no campo da comanda: o leitor de código de barras funciona como teclado.
        raiz.sceneProperty().addListener((obs, antes, agora) -> focarComanda());
    }

    /** Assinaturas (balança, notificações) canceladas quando a tela sai. */
    public void cancelarAoSair(Runnable cancelamento) {
        aoSair.add(cancelamento);
    }

    @Override
    public Node raiz() {
        return raiz;
    }

    @Override
    public void recarregar() {
        aoRecarregar.run();
    }

    @Override
    public void aoSair() {
        aoSair.forEach(Runnable::run);
        aoSair.clear();
    }

    private Node topo() {
        Label rotulo = new Label("Comanda");
        rotulo.getStyleClass().add("rotulo-grande");
        campoComanda.getStyleClass().add("campo-comanda");
        campoComanda.setPromptText("Leia ou digite o número");
        campoComanda.textProperty().bindBidirectional(modelo.numeroDigitadoProperty());
        campoComanda.setOnAction(e -> modelo.confirmarComanda());
        campoComanda.focusedProperty().addListener((obs, tinha, tem) -> {
            if (!tem) {
                focarComanda();
            }
        });

        Label comanda = new Label();
        comanda.getStyleClass().add("comanda-atual");
        comanda.textProperty()
                .bind(Bindings.createStringBinding(
                        () -> descricao(
                                modelo.numeroAtualProperty().get(),
                                modelo.comandaProperty().get()),
                        modelo.numeroAtualProperty(),
                        modelo.comandaProperty()));

        HBox topo = new HBox(16, rotulo, campoComanda, comanda);
        topo.setAlignment(Pos.CENTER_LEFT);
        topo.setPadding(new Insets(16));
        HBox.setHgrow(comanda, Priority.ALWAYS);
        return topo;
    }

    private Node centro() {
        Label peso = new Label();
        peso.getStyleClass().add("mostrador-peso");
        peso.textProperty().bind(modelo.pesoExibidoProperty());

        Label situacao = new Label();
        situacao.getStyleClass().add("situacao-peso");
        situacao.textProperty().bind(modelo.situacaoPesoProperty());

        Label aviso = new Label();
        aviso.getStyleClass().add("aviso-balanca");
        aviso.textProperty().bind(modelo.avisoBalancaProperty());
        aviso.visibleProperty().bind(modelo.avisoBalancaProperty().isNotEmpty());
        aviso.managedProperty().bind(aviso.visibleProperty());
        aviso.setWrapText(true);

        ComboBox<Produto> produto = new ComboBox<>(modelo.produtosPorQuilo());
        produto.valueProperty().bindBidirectional(modelo.produtoPorQuiloProperty());
        produto.setCellFactory(l -> celulaProduto());
        produto.setButtonCell(celulaProduto());
        produto.setFocusTraversable(false);
        produto.visibleProperty().bind(Bindings.size(modelo.produtosPorQuilo()).greaterThan(1));
        produto.managedProperty().bind(produto.visibleProperty());
        produto.setOnHidden(e -> focarComanda());

        Button lancar = new Button("Lançar pesagem");
        lancar.getStyleClass().addAll("accent", "botao-grande");
        lancar.setFocusTraversable(false);
        lancar.visibleProperty()
                .bind(modelo.lancamentoAutomaticoProperty()
                        .not()
                        .and(modelo.pesagemPendenteProperty().isNotNull()));
        lancar.managedProperty().bind(lancar.visibleProperty());
        lancar.setOnAction(e -> {
            modelo.confirmarPesagem();
            focarComanda();
        });

        Label mensagem = new Label();
        mensagem.getStyleClass().add("mensagem-operacao");
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.setWrapText(true);
        modelo.mensagemDeErroProperty().addListener((obs, antes, erro) -> estiloDaMensagem(mensagem, erro));
        estiloDaMensagem(mensagem, false);

        VBox centro = new VBox(12, peso, situacao, aviso, produto, lancar, mensagem);
        centro.setAlignment(Pos.CENTER);
        centro.setPadding(new Insets(16));
        return centro;
    }

    private Node unitarios() {
        FlowPane botoes = new FlowPane(8, 8);
        botoes.setPrefWrapLength(360);
        botoes.setPadding(new Insets(16));
        botoes.getStyleClass().add("itens-unitarios");
        Runnable montar = () -> {
            botoes.getChildren().clear();
            for (Produto produto : modelo.produtosUnitarios()) {
                Button botao = new Button(produto.nome() + "\n" + Formatos.dinheiro(produto.preco()));
                botao.getStyleClass().add("botao-item");
                botao.setFocusTraversable(false);
                botao.setOnAction(e -> {
                    modelo.lancarItem(produto);
                    focarComanda();
                });
                botoes.getChildren().add(botao);
            }
        };
        modelo.produtosUnitarios().addListener((ListChangeListener<Produto>) mudanca -> montar.run());
        montar.run();
        Label titulo = new Label("Itens");
        titulo.getStyleClass().add("secao");
        VBox lado = new VBox(titulo, botoes);
        lado.setPadding(new Insets(0, 8, 0, 0));
        return lado;
    }

    private Node rodape() {
        ListView<BalancaViewModel.Lancamento> lista = new ListView<>(modelo.ultimos());
        lista.setPrefHeight(170);
        lista.setFocusTraversable(false);
        lista.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(BalancaViewModel.Lancamento item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(
                        vazio || item == null
                                ? null
                                : Formatos.hora(item.quando()) + "   Comanda " + item.numeroComanda() + "   "
                                        + item.descricao() + "   " + item.valor());
            }
        });
        Label titulo = new Label("Últimos lançamentos deste terminal");
        titulo.getStyleClass().add("secao");
        VBox rodape = new VBox(4, titulo, lista);
        rodape.setPadding(new Insets(0, 16, 16, 16));
        return rodape;
    }

    private void focarComanda() {
        Platform.runLater(() -> {
            if (raiz.getScene() != null && !campoComanda.isFocused()) {
                campoComanda.requestFocus();
            }
        });
    }

    private static void estiloDaMensagem(Label mensagem, boolean erro) {
        mensagem.getStyleClass().removeAll("mensagem-sucesso", "mensagem-erro");
        mensagem.getStyleClass().add(erro ? "mensagem-erro" : "mensagem-sucesso");
    }

    private static String descricao(Integer numero, Comanda comanda) {
        if (numero == null) {
            return "Nenhuma comanda lida";
        }
        if (comanda == null) {
            return "Comanda " + numero + " (nova)";
        }
        return "Comanda " + numero + " — "
                + comanda.itens().stream().filter(i -> !i.cancelado()).count() + " itens — "
                + Formatos.dinheiro(comanda.total());
    }

    private static ListCell<Produto> celulaProduto() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Produto produto, boolean vazio) {
                super.updateItem(produto, vazio);
                setText(
                        vazio || produto == null
                                ? null
                                : produto.nome() + " — " + Formatos.dinheiro(produto.preco()) + "/kg");
            }
        };
    }
}
