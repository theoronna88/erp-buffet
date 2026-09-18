package com.suxberger.erp.terminal.telas.producao;

import static com.suxberger.erp.terminal.telas.comum.Componentes.campoTexto;
import static com.suxberger.erp.terminal.telas.comum.Componentes.celula;
import static com.suxberger.erp.terminal.telas.comum.Componentes.coluna;
import static com.suxberger.erp.terminal.telas.comum.Componentes.confirmarFormulario;
import static com.suxberger.erp.terminal.telas.comum.Componentes.conversor;
import static com.suxberger.erp.terminal.telas.comum.Componentes.grade;
import static com.suxberger.erp.terminal.telas.comum.Componentes.marcador;
import static com.suxberger.erp.terminal.telas.comum.Componentes.secao;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.terminal.navegacao.Tela;
import com.suxberger.erp.terminal.ui.Formatos;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Produção: fichas técnicas das preparações (e, na etapa seguinte, a produção do dia e as sobras). */
public class TelaProducao implements Tela {

    private final FichasViewModel fichas;
    private final BorderPane raiz = new BorderPane();
    private final TabPane abas = new TabPane();
    private final List<Runnable> recarregar = new ArrayList<>();
    private final TableView<Preparacao> tabelaFichas = new TableView<>();

    public TelaProducao(FichasViewModel fichas) {
        this.fichas = fichas;
        abas.getTabs().add(new Tab("Fichas técnicas", abaFichas()));
        abas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        raiz.setCenter(abas);
        recarregar.add(fichas::carregar);
        fichas.carregar();
    }

    @Override
    public Node raiz() {
        return raiz;
    }

    @Override
    public void recarregar() {
        recarregar.forEach(Runnable::run);
    }

    private Node abaFichas() {
        tabelaFichas.setItems(fichas.preparacoes());
        tabelaFichas
                .getColumns()
                .addAll(List.of(
                        coluna("Preparação", Preparacao::nome),
                        coluna("Rendimento", p -> Formatos.quantidade(p.rendimentoKg(), "kg")),
                        coluna("Insumos", p -> String.valueOf(p.itens().size())),
                        coluna("Custo da receita", p -> Formatos.dinheiro(p.custoReceita())),
                        coluna("Custo por kg", p -> Formatos.custo(p.custoPorKg())),
                        coluna("Situação", p -> p.ativa() ? "Ativa" : "Inativa")));
        tabelaFichas.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelaFichas.setPlaceholder(new Label("Nenhuma preparação cadastrada."));
        VBox.setVgrow(tabelaFichas, Priority.ALWAYS);

        HBox acoes = new HBox(8);
        if (fichas.podeEditar()) {
            Button nova = new Button("Nova preparação");
            nova.getStyleClass().add("accent");
            nova.setOnAction(e -> editarFicha(Optional.empty()));
            Button editar = new Button("Editar ficha");
            editar.setOnAction(
                    e -> Optional.ofNullable(tabelaFichas.getSelectionModel().getSelectedItem())
                            .ifPresentOrElse(
                                    p -> editarFicha(Optional.of(p)),
                                    () -> fichas.mensagemProperty().set("Selecione uma preparação na lista.")));
            acoes.getChildren().addAll(nova, editar);
        } else {
            acoes.getChildren().add(new Label("Só consulta: fichas técnicas são editadas pela gerência."));
        }
        Label mensagem = new Label();
        mensagem.textProperty().bind(fichas.mensagemProperty());
        mensagem.getStyleClass().add("mensagem-status");
        mensagem.setWrapText(true);
        VBox conteudo = new VBox(8, acoes, tabelaFichas, mensagem);
        conteudo.setPadding(new Insets(12));
        return conteudo;
    }

    private void editarFicha(Optional<Preparacao> existente) {
        FormularioDeFicha formulario = new FormularioDeFicha();
        existente.ifPresent(p -> formulario.carregar(p, fichas.insumos()));

        GridPane campos = grade();
        campos.addRow(0, new Label("Nome"), campoTexto(formulario.nome));
        campos.addRow(1, new Label("A receita rende (kg)"), campoTexto(formulario.rendimentoKg));
        campos.addRow(2, new Label(""), marcador("Ativa (aparece na produção do dia)", formulario.ativa));

        TableView<FormularioDeFicha.Linha> linhas = new TableView<>(formulario.linhas);
        linhas.getColumns()
                .addAll(List.of(
                        coluna("Insumo", l -> l.insumo().nome()),
                        coluna(
                                "Quantidade",
                                l -> Formatos.quantidade(
                                        l.quantidade(), l.insumo().unidade().sigla())),
                        coluna(
                                "Custo médio",
                                l -> Formatos.custo(l.insumo().custoMedio()) + "/"
                                        + l.insumo().unidade().sigla()),
                        coluna("Custo", l -> Formatos.dinheiro(l.custo()))));
        linhas.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        linhas.setPrefHeight(220);
        linhas.setPlaceholder(new Label("Acrescente os insumos de uma receita."));

        ComboBox<Insumo> insumo = new ComboBox<>(fichas.insumos());
        insumo.setConverter(conversor(i -> i.nome() + " (" + i.unidade().sigla() + ")"));
        insumo.setCellFactory(l -> celula(i -> i.nome() + " (" + i.unidade().sigla() + ")"));
        insumo.setPromptText("Insumo");
        TextField quantidade = new TextField();
        quantidade.setPromptText("Quantidade");
        quantidade.setPrefWidth(110);
        Label erro = new Label();
        erro.getStyleClass().add("mensagem-erro");
        Button adicionar = new Button("Acrescentar");
        adicionar.setOnAction(e -> {
            try {
                formulario.adicionar(insumo.getValue(), quantidade.getText());
                quantidade.clear();
                erro.setText("");
            } catch (IllegalArgumentException ex) {
                erro.setText(ex.getMessage());
            }
        });
        Button remover = new Button("Remover linha");
        remover.setOnAction(e -> Optional.ofNullable(linhas.getSelectionModel().getSelectedItem())
                .ifPresent(formulario.linhas::remove));
        HBox novaLinha = new HBox(8, insumo, quantidade, adicionar, remover);
        novaLinha.setAlignment(Pos.CENTER_LEFT);

        Label custo = new Label();
        custo.textProperty()
                .bind(Bindings.createStringBinding(
                        () -> formulario
                                .custoPorKg()
                                .map(c -> "Custo estimado: " + Formatos.custo(c) + " por kg")
                                .orElse("Informe o rendimento para ver o custo por kg."),
                        formulario.linhas,
                        formulario.rendimentoKg));
        custo.getStyleClass().add("secao");

        VBox conteudo = new VBox(8, campos, secao("Ficha técnica (uma receita)"), linhas, novaLinha, erro, custo);
        conteudo.setPrefWidth(720);
        String titulo = existente.map(p -> "Ficha de \"" + p.nome() + "\"").orElse("Nova preparação");
        if (confirmarFormulario(titulo, conteudo)) {
            fichas.salvar(formulario);
        }
    }
}
