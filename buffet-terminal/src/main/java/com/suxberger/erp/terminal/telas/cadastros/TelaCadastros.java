package com.suxberger.erp.terminal.telas.cadastros;

import static com.suxberger.erp.terminal.telas.comum.Componentes.campoTexto;
import static com.suxberger.erp.terminal.telas.comum.Componentes.coluna;
import static com.suxberger.erp.terminal.telas.comum.Componentes.confirmarFormulario;
import static com.suxberger.erp.terminal.telas.comum.Componentes.escolha;
import static com.suxberger.erp.terminal.telas.comum.Componentes.grade;
import static com.suxberger.erp.terminal.telas.comum.Componentes.marcador;

import com.suxberger.erp.contrato.catalogo.Categoria;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.terminal.navegacao.Tela;
import com.suxberger.erp.terminal.ui.Formatos;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Tela de cadastros: produtos (por quilo e unitários) e categorias. */
public class TelaCadastros implements Tela {

    private final CadastrosViewModel modelo;
    private final BorderPane raiz = new BorderPane();
    private final TableView<Produto> tabelaProdutos = new TableView<>();
    private final TableView<Categoria> tabelaCategorias = new TableView<>();

    public TelaCadastros(CadastrosViewModel modelo) {
        this.modelo = modelo;
        TabPane abas = new TabPane(new Tab("Produtos", produtos()), new Tab("Categorias", categorias()));
        abas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        Label mensagem = new Label();
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.getStyleClass().add("mensagem-status");
        raiz.setCenter(abas);
        raiz.setBottom(mensagem);
        BorderPane.setMargin(mensagem, new Insets(8));
        modelo.carregar();
    }

    @Override
    public Node raiz() {
        return raiz;
    }

    @Override
    public void recarregar() {
        modelo.carregar();
    }

    private Node produtos() {
        tabelaProdutos.setItems(modelo.produtos());
        tabelaProdutos
                .getColumns()
                .addAll(List.of(
                        coluna("Nome", Produto::nome),
                        coluna("Categoria", p -> modelo.nomeDaCategoria(p.categoriaId())),
                        coluna("Tipo", p -> p.tipo() == TipoProduto.POR_QUILO ? "Por quilo" : "Unitário"),
                        coluna(
                                "Preço",
                                p -> Formatos.dinheiro(p.preco()) + (p.tipo() == TipoProduto.POR_QUILO ? "/kg" : "")),
                        coluna(
                                "Código de barras",
                                p -> Optional.ofNullable(p.codigoBarras()).orElse("")),
                        coluna("Situação", p -> p.ativo() ? "Ativo" : "Inativo")));
        tabelaProdutos.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabelaProdutos, Priority.ALWAYS);

        Button novo = new Button("Novo produto");
        novo.getStyleClass().add("accent");
        novo.setOnAction(e -> editarProduto(Optional.empty()));
        Button editar = new Button("Editar");
        editar.setOnAction(e -> selecionado(tabelaProdutos).ifPresent(p -> editarProduto(Optional.of(p))));
        Button alternar = new Button("Ativar/Desativar");
        alternar.setOnAction(e -> selecionado(tabelaProdutos).ifPresent(modelo::alternarAtivo));
        tabelaProdutos.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                selecionado(tabelaProdutos).ifPresent(p -> editarProduto(Optional.of(p)));
            }
        });

        VBox conteudo = new VBox(8, new HBox(8, novo, editar, alternar), tabelaProdutos);
        conteudo.setPadding(new Insets(12));
        return conteudo;
    }

    private Node categorias() {
        tabelaCategorias.setItems(modelo.categorias());
        tabelaCategorias
                .getColumns()
                .addAll(List.of(coluna("Nome", Categoria::nome), coluna("Ordem", c -> String.valueOf(c.ordem()))));
        tabelaCategorias.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabelaCategorias, Priority.ALWAYS);

        Button nova = new Button("Nova categoria");
        nova.getStyleClass().add("accent");
        nova.setOnAction(e -> editarCategoria(Optional.empty()));
        Button editar = new Button("Editar");
        editar.setOnAction(e -> selecionado(tabelaCategorias).ifPresent(c -> editarCategoria(Optional.of(c))));

        VBox conteudo = new VBox(8, new HBox(8, nova, editar), tabelaCategorias);
        conteudo.setPadding(new Insets(12));
        return conteudo;
    }

    private void editarProduto(Optional<Produto> existente) {
        FormularioDeProduto formulario = new FormularioDeProduto();
        existente.ifPresent(p -> formulario.carregar(p, modelo.categorias()));
        if (existente.isEmpty() && !modelo.categorias().isEmpty()) {
            formulario.categoria.set(modelo.categorias().getFirst());
        }
        GridPane campos = grade();
        campos.addRow(0, new Label("Nome"), campoTexto(formulario.nome));
        campos.addRow(1, new Label("Categoria"), escolha(modelo.categorias(), formulario.categoria, Categoria::nome));
        campos.addRow(
                2,
                new Label("Tipo"),
                escolha(
                        Arrays.asList(TipoProduto.values()),
                        formulario.tipo,
                        t -> t == TipoProduto.POR_QUILO ? "Por quilo (balança)" : "Unitário"));
        campos.addRow(3, new Label("Preço (R$ por kg ou por unidade)"), campoTexto(formulario.preco));
        campos.addRow(4, new Label("Código de barras (opcional)"), campoTexto(formulario.codigoBarras));
        campos.addRow(5, new Label(""), marcador("Ativo (aparece na balança e no caixa)", formulario.ativo));
        String titulo = existente.map(p -> "Editar \"" + p.nome() + "\"").orElse("Novo produto");
        if (confirmarFormulario(titulo, campos)) {
            modelo.salvarProduto(formulario);
        }
    }

    private void editarCategoria(Optional<Categoria> existente) {
        StringProperty nome =
                new SimpleStringProperty(existente.map(Categoria::nome).orElse(""));
        StringProperty ordem = new SimpleStringProperty(
                existente.map(c -> String.valueOf(c.ordem())).orElse("1"));
        GridPane campos = grade();
        campos.addRow(0, new Label("Nome"), campoTexto(nome));
        campos.addRow(1, new Label("Ordem de exibição"), campoTexto(ordem));
        String titulo = existente.map(c -> "Editar \"" + c.nome() + "\"").orElse("Nova categoria");
        if (confirmarFormulario(titulo, campos)) {
            modelo.salvarCategoria(existente.map(Categoria::id), nome.get(), ordem.get());
        }
    }

    private <T> Optional<T> selecionado(TableView<T> tabela) {
        T item = tabela.getSelectionModel().getSelectedItem();
        if (item == null) {
            modelo.mensagemProperty().set("Selecione um item na lista.");
        }
        return Optional.ofNullable(item);
    }
}
