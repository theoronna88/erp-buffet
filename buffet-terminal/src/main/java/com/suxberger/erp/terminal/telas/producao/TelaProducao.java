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
import com.suxberger.erp.contrato.producao.DestinoSobra;
import com.suxberger.erp.contrato.producao.LancamentoProducao;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.ProducaoDoDia;
import com.suxberger.erp.contrato.producao.Sobra;
import com.suxberger.erp.terminal.navegacao.Tela;
import com.suxberger.erp.terminal.telas.comum.Componentes;
import com.suxberger.erp.terminal.telas.comum.Dialogos;
import com.suxberger.erp.terminal.ui.Formatos;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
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

/** Produção do dia, sobras por cuba e fichas técnicas das preparações. */
public class TelaProducao implements Tela {

    private final FichasViewModel fichas;
    private final ProducaoDoDiaViewModel dia;
    private final BorderPane raiz = new BorderPane();
    private final TabPane abas = new TabPane();
    private final List<Runnable> recarregar = new ArrayList<>();
    private final TableView<Preparacao> tabelaFichas = new TableView<>();

    public TelaProducao(FichasViewModel fichas, ProducaoDoDiaViewModel dia) {
        this.fichas = fichas;
        this.dia = dia;
        abas.getTabs()
                .addAll(
                        new Tab("Produção do dia", abaProducao()),
                        new Tab("Sobras por cuba", abaSobras()),
                        new Tab("Fichas técnicas", abaFichas()));
        abas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        DatePicker data = new DatePicker();
        data.valueProperty().bindBidirectional(dia.dataProperty());
        data.valueProperty().addListener((obs, antes, agora) -> dia.carregar());
        Button hoje = new Button("Hoje");
        hoje.setOnAction(e -> data.setValue(LocalDate.now()));
        Label mensagem = new Label();
        mensagem.textProperty().bind(dia.mensagemProperty());
        mensagem.getStyleClass().add("mensagem-status");
        mensagem.setWrapText(true);
        HBox topo = new HBox(8, new Label("Dia"), data, hoje);
        topo.setAlignment(Pos.CENTER_LEFT);
        topo.setPadding(new Insets(12, 12, 0, 12));
        raiz.setTop(topo);
        raiz.setCenter(abas);
        raiz.setBottom(mensagem);
        BorderPane.setMargin(mensagem, new Insets(8));
        recarregar.add(fichas::carregar);
        recarregar.add(dia::carregar);
        recarregar();
    }

    private Node abaProducao() {
        ComboBox<Preparacao> preparacao = escolhaDePreparacao();
        TextField kg = new TextField();
        kg.setPromptText("kg produzidos");
        kg.setPrefWidth(130);
        Button lancar = new Button("Lançar produção");
        lancar.getStyleClass().add("accent");
        Runnable acao = () -> {
            dia.produzir(preparacao.getValue(), kg.getText());
            kg.clear();
        };
        lancar.setOnAction(e -> acao.run());
        kg.setOnAction(e -> acao.run());
        HBox novo = new HBox(8, preparacao, kg, lancar);
        novo.setAlignment(Pos.CENTER_LEFT);

        TableView<ProducaoDoDia.PorPreparacao> resumo = new TableView<>(dia.porPreparacao());
        resumo.getColumns()
                .addAll(List.of(
                        coluna("Preparação", ProducaoDoDia.PorPreparacao::preparacao),
                        coluna("Produzido", p -> Formatos.quantidade(p.produzidoKg(), "kg")),
                        coluna("Custo", p -> Formatos.dinheiro(p.custo())),
                        coluna("Sobra", p -> Formatos.quantidade(p.sobraKg(), "kg")),
                        coluna(
                                "Servido",
                                p -> Formatos.quantidade(p.produzidoKg().subtract(p.sobraKg()), "kg"))));
        resumo.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        resumo.setPlaceholder(new Label("Nada produzido neste dia."));
        resumo.setPrefHeight(200);

        TableView<LancamentoProducao> lancamentos = new TableView<>(dia.lancamentos());
        lancamentos
                .getColumns()
                .addAll(List.of(
                        coluna("Hora", l -> Formatos.hora(l.registradoEm())),
                        coluna("Preparação", LancamentoProducao::preparacao),
                        coluna("kg", l -> Formatos.quantidade(l.kg(), "kg")),
                        coluna("Custo", l -> Formatos.dinheiro(l.custo())),
                        coluna("Quem", LancamentoProducao::operador),
                        coluna("Situação", l -> l.cancelado() ? "Cancelado: " + l.motivoCancelamento() : "Ok")));
        lancamentos.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        lancamentos.setPlaceholder(new Label("Nenhum lançamento neste dia."));
        VBox.setVgrow(lancamentos, Priority.ALWAYS);
        Button cancelar = new Button("Cancelar lançamento…");
        cancelar.getStyleClass().add("danger");
        cancelar.setOnAction(e -> Optional.ofNullable(
                        lancamentos.getSelectionModel().getSelectedItem())
                .ifPresentOrElse(
                        l -> Dialogos.pedirMotivo("Cancelar lançamento de produção")
                                .ifPresent(m -> dia.cancelar(l, m)),
                        () -> dia.mensagemProperty().set("Selecione um lançamento na lista.")));

        VBox conteudo = new VBox(8, novo, secao("Total do dia"), resumo, secao("Lançamentos"), lancamentos, cancelar);
        conteudo.setPadding(new Insets(12));
        return conteudo;
    }

    private Node abaSobras() {
        ComboBox<Preparacao> preparacao = escolhaDePreparacao();
        TextField cuba = new TextField();
        cuba.setPromptText("Cuba (ex.: 3)");
        cuba.setPrefWidth(110);
        TextField kg = new TextField();
        kg.setPromptText("kg de sobra");
        kg.setPrefWidth(110);
        ComboBox<DestinoSobra> destino = new ComboBox<>(FXCollections.observableArrayList(DestinoSobra.values()));
        destino.setConverter(conversor(TelaProducao::destino));
        destino.setCellFactory(l -> celula(TelaProducao::destino));
        destino.setValue(DestinoSobra.DESCARTE);
        Button registrar = new Button("Registrar sobra");
        registrar.getStyleClass().add("accent");
        Runnable acao = () -> {
            dia.sobra(preparacao.getValue(), cuba.getText(), kg.getText(), destino.getValue());
            cuba.clear();
            kg.clear();
        };
        registrar.setOnAction(e -> acao.run());
        kg.setOnAction(e -> acao.run());
        HBox nova = new HBox(8, cuba, preparacao, kg, destino, registrar);
        nova.setAlignment(Pos.CENTER_LEFT);

        TableView<Sobra> sobras = new TableView<>(dia.sobras());
        sobras.getColumns()
                .addAll(List.of(
                        coluna("Hora", s -> Formatos.hora(s.registradoEm())),
                        coluna("Cuba", Sobra::cuba),
                        coluna("Preparação", Sobra::preparacao),
                        coluna("kg", s -> Formatos.quantidade(s.kg(), "kg")),
                        coluna("Destino", s -> destino(s.destino())),
                        coluna("Quem", Sobra::operador)));
        sobras.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        sobras.setPlaceholder(new Label("Nenhuma sobra registrada neste dia."));
        VBox.setVgrow(sobras, Priority.ALWAYS);
        Button excluir = new Button("Excluir sobra");
        excluir.setOnAction(e -> Optional.ofNullable(sobras.getSelectionModel().getSelectedItem())
                .filter(s -> Componentes.confirmar("Excluir a sobra da " + s.cuba() + "?"))
                .ifPresent(dia::excluir));

        Label explicacao = new Label("Ao fim do serviço, pese o que voltou de cada cuba. Descarte é desperdício;"
                + " reaproveitamento (guardado para amanhã) sai do custo do dia.");
        explicacao.setWrapText(true);
        VBox conteudo = new VBox(8, explicacao, nova, sobras, excluir);
        conteudo.setPadding(new Insets(12));
        return conteudo;
    }

    private ComboBox<Preparacao> escolhaDePreparacao() {
        ComboBox<Preparacao> preparacao = new ComboBox<>(dia.preparacoes());
        preparacao.setConverter(conversor(Preparacao::nome));
        preparacao.setCellFactory(l -> celula(Preparacao::nome));
        preparacao.setPromptText("Preparação");
        preparacao.setPrefWidth(220);
        return preparacao;
    }

    private static String destino(DestinoSobra destino) {
        return destino == DestinoSobra.DESCARTE ? "Descarte" : "Reaproveitamento";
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
