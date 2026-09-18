package com.suxberger.erp.terminal.telas.relatorios;

import static com.suxberger.erp.terminal.telas.comum.Componentes.coluna;

import com.suxberger.erp.contrato.relatorios.RelatorioDeProducao;
import com.suxberger.erp.contrato.relatorios.RelatorioDeVendas;
import com.suxberger.erp.terminal.impressao.Layouts;
import com.suxberger.erp.terminal.navegacao.Tela;
import com.suxberger.erp.terminal.ui.Formatos;
import java.io.File;
import java.util.List;
import java.util.Locale;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/** Relatório de vendas por período, com exportação CSV e impressão A4. */
public class TelaRelatorios implements Tela {

    private final RelatoriosViewModel modelo;
    private final BorderPane raiz = new BorderPane();
    private final FlowPane resumo = new FlowPane(24, 8);

    private final TableView<RelatorioDeVendas.PorHora> porHora = tabela(List.of(
            coluna("Hora", h -> String.format("%02dh", h.hora())),
            coluna("Comandas", h -> String.valueOf(h.comandas())),
            coluna("Total", h -> Formatos.dinheiro(h.total()))));
    private final TableView<RelatorioDeVendas.PorForma> porForma = tabela(List.of(
            coluna("Forma", f -> Layouts.nomeDaForma(f.forma())),
            coluna("Comandas", f -> String.valueOf(f.comandas())),
            coluna("Valor", f -> Formatos.dinheiro(f.valor()))));
    private final TableView<RelatorioDeVendas.PorOperador> porOperador = tabela(List.of(
            coluna("Operador", RelatorioDeVendas.PorOperador::operador),
            coluna("Comandas", o -> String.valueOf(o.comandas())),
            coluna("Total", o -> Formatos.dinheiro(o.total()))));
    private final TableView<RelatorioDeVendas.ItemCancelado> itensCancelados = tabela(List.of(
            coluna("Quando", i -> Formatos.dataHora(i.em())),
            coluna("Comanda", i -> String.valueOf(i.comanda())),
            coluna("Item", RelatorioDeVendas.ItemCancelado::descricao),
            coluna("Valor", i -> Formatos.dinheiro(i.valor())),
            coluna("Motivo", RelatorioDeVendas.ItemCancelado::motivo),
            coluna("Operador", RelatorioDeVendas.ItemCancelado::operador),
            coluna("Autorizado por", RelatorioDeVendas.ItemCancelado::autorizador)));
    private final TableView<RelatorioDeVendas.ComandaCancelada> comandasCanceladas = tabela(List.of(
            coluna("Quando", c -> Formatos.dataHora(c.em())),
            coluna("Comanda", c -> String.valueOf(c.comanda())),
            coluna("Total", c -> Formatos.dinheiro(c.total())),
            coluna("Motivo", RelatorioDeVendas.ComandaCancelada::motivo),
            coluna("Operador", RelatorioDeVendas.ComandaCancelada::operador),
            coluna("Autorizado por", RelatorioDeVendas.ComandaCancelada::autorizador)));
    private final TableView<RelatorioDeVendas.Desconto> descontos = tabela(List.of(
            coluna("Quando", d -> Formatos.dataHora(d.em())),
            coluna("Comanda", d -> String.valueOf(d.comanda())),
            coluna("Valor", d -> Formatos.dinheiro(d.valor())),
            coluna("Motivo", RelatorioDeVendas.Desconto::motivo),
            coluna("Operador", RelatorioDeVendas.Desconto::operador),
            coluna("Autorizado por", RelatorioDeVendas.Desconto::autorizador)));

    private final FlowPane resumoDeProducao = new FlowPane(24, 8);
    private final TableView<RelatorioDeProducao.PorPreparacao> porPreparacao = tabela(List.of(
            coluna("Preparação", RelatorioDeProducao.PorPreparacao::preparacao),
            coluna("Produzido", x -> Formatos.quantidade(x.produzidoKg(), "kg")),
            coluna("Custo", x -> Formatos.dinheiro(x.custoProduzido())),
            coluna("Custo/kg", x -> Formatos.custo(x.custoPorKg())),
            coluna("Descartado", x -> Formatos.quantidade(x.descartadoKg(), "kg")),
            coluna("Valor descartado", x -> Formatos.dinheiro(x.valorDescartado())),
            coluna("Reaproveitado", x -> Formatos.quantidade(x.reaproveitadoKg(), "kg")),
            coluna("Servido", x -> Formatos.quantidade(x.servidoKg(), "kg")),
            coluna("Desperdício", x -> x.desperdicioPercentual().toPlainString().replace('.', ',') + "%")));

    public TelaRelatorios(RelatoriosViewModel modelo) {
        this.modelo = modelo;
        DatePicker de = new DatePicker();
        de.valueProperty().bindBidirectional(modelo.deProperty());
        DatePicker ate = new DatePicker();
        ate.valueProperty().bindBidirectional(modelo.ateProperty());
        Button hoje = new Button("Hoje");
        hoje.setOnAction(e -> modelo.hoje());
        Button gerar = new Button("Gerar");
        gerar.getStyleClass().add("accent");
        gerar.setOnAction(e -> modelo.gerar());
        Button csv = new Button("Exportar CSV…");
        csv.setOnAction(e -> exportar());
        Button imprimir = new Button("Imprimir (A4)");
        imprimir.setOnAction(e -> modelo.imprimirA4());
        csv.disableProperty().bind(modelo.relatorioProperty().isNull());
        imprimir.disableProperty().bind(modelo.relatorioProperty().isNull());
        HBox filtros = new HBox(8, new Label("De"), de, new Label("até"), ate, hoje, gerar, csv, imprimir);
        filtros.setAlignment(Pos.CENTER_LEFT);

        TabPane detalhes = new TabPane(
                new Tab("Por forma", porForma),
                new Tab("Por operador", porOperador),
                new Tab("Por hora", porHora),
                new Tab("Itens cancelados", itensCancelados),
                new Tab("Comandas canceladas", comandasCanceladas),
                new Tab("Descontos", descontos),
                new Tab("Produção e CMV", abaProducao()));
        detalhes.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Label mensagem = new Label();
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.getStyleClass().add("mensagem-status");
        VBox topo = new VBox(12, filtros, resumo);
        topo.setPadding(new Insets(12));
        raiz.setTop(topo);
        raiz.setCenter(detalhes);
        raiz.setBottom(mensagem);
        BorderPane.setMargin(detalhes, new Insets(0, 12, 0, 12));
        BorderPane.setMargin(mensagem, new Insets(8));

        modelo.relatorioProperty().addListener((obs, antes, agora) -> mostrar(agora));
        modelo.producaoProperty().addListener((obs, antes, agora) -> mostrarProducao(agora));
        modelo.gerar();
    }

    @Override
    public Node raiz() {
        return raiz;
    }

    @Override
    public void recarregar() {
        modelo.gerar();
    }

    private void mostrar(RelatorioDeVendas r) {
        if (r == null) {
            return;
        }
        RelatorioDeVendas.Resumo s = r.resumo();
        resumo.getChildren()
                .setAll(
                        indicador("Comandas", String.valueOf(s.comandas())),
                        indicador("Total vendido", Formatos.dinheiro(s.total())),
                        indicador("Ticket médio", Formatos.dinheiro(s.ticketMedio())),
                        indicador(
                                "Peso vendido",
                                String.format(Locale.of("pt", "BR"), "%.3f kg", s.pesoGramas() / 1000.0)),
                        indicador("Descontos", Formatos.dinheiro(s.descontos())),
                        indicador(
                                "Itens cancelados",
                                s.itensCancelados() + " (" + Formatos.dinheiro(s.valorCancelado()) + ")"));
        porHora.setItems(FXCollections.observableArrayList(r.porHora()));
        porForma.setItems(FXCollections.observableArrayList(r.porForma()));
        porOperador.setItems(FXCollections.observableArrayList(r.porOperador()));
        itensCancelados.setItems(FXCollections.observableArrayList(r.itensCancelados()));
        comandasCanceladas.setItems(FXCollections.observableArrayList(r.comandasCanceladas()));
        descontos.setItems(FXCollections.observableArrayList(r.descontos()));
    }

    private Node abaProducao() {
        Label explicacao =
                new Label("Custo do dia = produzido − reaproveitado (fica para amanhã). Desperdício = descarte,"
                        + " valorado ao custo por kg da preparação no dia. CMV = custo do dia ÷ faturamento.");
        explicacao.setWrapText(true);
        VBox conteudo = new VBox(10, explicacao, resumoDeProducao, porPreparacao);
        VBox.setVgrow(porPreparacao, javafx.scene.layout.Priority.ALWAYS);
        conteudo.setPadding(new Insets(12, 0, 0, 0));
        return conteudo;
    }

    private void mostrarProducao(RelatorioDeProducao p) {
        if (p == null) {
            return;
        }
        RelatorioDeProducao.Resumo q = p.resumo();
        resumoDeProducao
                .getChildren()
                .setAll(
                        indicador("Custo do dia", Formatos.dinheiro(q.custoDoDia())),
                        indicador(
                                "CMV",
                                q.cmvPercentual() == null
                                        ? "—"
                                        : q.cmvPercentual().toPlainString().replace('.', ',') + "%"),
                        indicador(
                                "Desperdício",
                                Formatos.quantidade(q.descartadoKg(), "kg") + " · "
                                        + Formatos.dinheiro(q.valorDescartado()) + " · "
                                        + q.desperdicioPercentual()
                                                .toPlainString()
                                                .replace('.', ',') + "%"),
                        indicador("Produzido", Formatos.quantidade(q.produzidoKg(), "kg")),
                        indicador("Servido", Formatos.quantidade(q.servidoKg(), "kg")),
                        indicador("Vendido na balança", Formatos.quantidade(q.pesoVendidoKg(), "kg")));
        porPreparacao.setItems(FXCollections.observableArrayList(p.porPreparacao()));
    }

    private void exportar() {
        FileChooser escolha = new FileChooser();
        escolha.setTitle("Exportar relatório");
        escolha.setInitialFileName(modelo.nomeDoArquivo());
        escolha.getExtensionFilters().add(new FileChooser.ExtensionFilter("Planilha CSV", "*.csv"));
        File arquivo = escolha.showSaveDialog(raiz.getScene().getWindow());
        if (arquivo != null) {
            modelo.exportarCsv(arquivo.toPath());
        }
    }

    private static Node indicador(String titulo, String valor) {
        Label nome = new Label(titulo);
        nome.getStyleClass().add("secao");
        Label numero = new Label(valor);
        numero.getStyleClass().add("valor-grande");
        return new VBox(2, nome, numero);
    }

    private static <T> TableView<T> tabela(List<TableColumn<T, String>> colunas) {
        TableView<T> tabela = new TableView<>();
        tabela.getColumns().addAll(colunas);
        tabela.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabela.setPlaceholder(new Label("Nada no período."));
        return tabela;
    }
}
