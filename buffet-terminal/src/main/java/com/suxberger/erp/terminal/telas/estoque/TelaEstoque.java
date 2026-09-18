package com.suxberger.erp.terminal.telas.estoque;

import static com.suxberger.erp.terminal.telas.comum.Componentes.campoTexto;
import static com.suxberger.erp.terminal.telas.comum.Componentes.coluna;
import static com.suxberger.erp.terminal.telas.comum.Componentes.confirmarFormulario;
import static com.suxberger.erp.terminal.telas.comum.Componentes.escolha;
import static com.suxberger.erp.terminal.telas.comum.Componentes.grade;
import static com.suxberger.erp.terminal.telas.comum.Componentes.marcador;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.estoque.MovimentoEstoque;
import com.suxberger.erp.contrato.estoque.Unidade;
import com.suxberger.erp.terminal.navegacao.Tela;
import com.suxberger.erp.terminal.ui.Formatos;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Insumos com saldo e custo médio; entradas, inventário e extrato. */
public class TelaEstoque implements Tela {

    private final EstoqueViewModel modelo;
    private final BorderPane raiz = new BorderPane();
    private final TableView<Insumo> tabela = new TableView<>();

    public TelaEstoque(EstoqueViewModel modelo) {
        this.modelo = modelo;
        tabela.setItems(modelo.insumos());
        tabela.getColumns()
                .addAll(List.of(
                        coluna("Insumo", Insumo::nome),
                        coluna(
                                "Saldo",
                                i -> Formatos.quantidade(i.saldo(), i.unidade().sigla())),
                        coluna(
                                "Mínimo",
                                i -> Formatos.quantidade(
                                        i.estoqueMinimo(), i.unidade().sigla())),
                        coluna(
                                "Custo médio",
                                i -> Formatos.custo(i.custoMedio()) + "/"
                                        + i.unidade().sigla()),
                        coluna("Valor em estoque", i -> Formatos.dinheiro(i.valorEmEstoque())),
                        coluna("Situação", TelaEstoque::situacao)));
        tabela.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabela.setPlaceholder(new Label("Nenhum insumo cadastrado."));
        tabela.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(Insumo insumo, boolean vazio) {
                super.updateItem(insumo, vazio);
                getStyleClass().remove("mensagem-erro");
                if (!vazio && insumo != null && insumo.ativo() && insumo.abaixoDoMinimo()) {
                    getStyleClass().add("mensagem-erro");
                }
            }
        });
        VBox.setVgrow(tabela, Priority.ALWAYS);

        Button novo = new Button("Novo insumo");
        novo.getStyleClass().add("accent");
        novo.setOnAction(e -> editar(Optional.empty()));
        Button editar = new Button("Editar");
        editar.setOnAction(e -> selecionado().ifPresent(i -> editar(Optional.of(i))));
        Button entrada = new Button("Entrada…");
        entrada.setOnAction(e -> selecionado().ifPresent(this::entrada));
        Button inventario = new Button("Inventário…");
        inventario.setOnAction(e -> selecionado().ifPresent(this::inventario));
        Button extrato = new Button("Extrato…");
        extrato.setOnAction(e -> selecionado().ifPresent(this::extrato));
        Label total = new Label();
        total.textProperty()
                .bind(Bindings.createStringBinding(
                        () -> "Valor em estoque: "
                                + Formatos.dinheiro(modelo.valorEmEstoque().get()),
                        modelo.valorEmEstoque()));
        total.getStyleClass().add("secao");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox acoes = new HBox(8, novo, editar, entrada, inventario, extrato, espaco, total);

        Label mensagem = new Label();
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.getStyleClass().add("mensagem-status");
        mensagem.setWrapText(true);
        VBox conteudo = new VBox(8, acoes, tabela);
        conteudo.setPadding(new Insets(12));
        raiz.setCenter(conteudo);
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

    private static String situacao(Insumo insumo) {
        if (!insumo.ativo()) {
            return "Inativo";
        }
        if (insumo.saldo().signum() < 0) {
            return "Saldo negativo: falta lançar entrada";
        }
        return insumo.abaixoDoMinimo() ? "Abaixo do mínimo" : "Ok";
    }

    private void editar(Optional<Insumo> existente) {
        StringProperty nome =
                new SimpleStringProperty(existente.map(Insumo::nome).orElse(""));
        SimpleObjectProperty<Unidade> unidade =
                new SimpleObjectProperty<>(existente.map(Insumo::unidade).orElse(Unidade.KG));
        StringProperty minimo = new SimpleStringProperty(existente
                .map(i -> i.estoqueMinimo().toPlainString().replace('.', ','))
                .orElse("0"));
        SimpleBooleanProperty ativo =
                new SimpleBooleanProperty(existente.map(Insumo::ativo).orElse(true));
        GridPane campos = grade();
        campos.addRow(0, new Label("Nome"), campoTexto(nome));
        campos.addRow(1, new Label("Unidade"), escolha(Arrays.asList(Unidade.values()), unidade, Unidade::sigla));
        campos.addRow(2, new Label("Estoque mínimo"), campoTexto(minimo));
        campos.addRow(3, new Label(""), marcador("Ativo", ativo));
        String titulo = existente.map(i -> "Editar \"" + i.nome() + "\"").orElse("Novo insumo");
        if (confirmarFormulario(titulo, campos)) {
            modelo.salvarInsumo(existente.map(Insumo::id), nome.get(), unidade.get(), minimo.get(), ativo.get());
        }
    }

    private void entrada(Insumo insumo) {
        StringProperty quantidade = new SimpleStringProperty("");
        StringProperty valor = new SimpleStringProperty("");
        StringProperty fornecedor = new SimpleStringProperty("");
        StringProperty documento = new SimpleStringProperty("");
        GridPane campos = grade();
        campos.addRow(0, new Label("Quantidade (" + insumo.unidade().sigla() + ")"), campoTexto(quantidade));
        campos.addRow(1, new Label("Valor total pago (R$)"), campoTexto(valor));
        campos.addRow(2, new Label("Fornecedor (opcional)"), campoTexto(fornecedor));
        campos.addRow(3, new Label("Nota / documento (opcional)"), campoTexto(documento));
        if (confirmarFormulario("Entrada de " + insumo.nome(), campos)) {
            modelo.entrada(insumo, quantidade.get(), valor.get(), fornecedor.get(), documento.get());
        }
    }

    private void inventario(Insumo insumo) {
        StringProperty contado = new SimpleStringProperty("");
        StringProperty observacao = new SimpleStringProperty("");
        GridPane campos = grade();
        campos.addRow(
                0,
                new Label("Saldo no sistema"),
                new Label(Formatos.quantidade(insumo.saldo(), insumo.unidade().sigla())));
        campos.addRow(1, new Label("Contado (" + insumo.unidade().sigla() + ")"), campoTexto(contado));
        campos.addRow(2, new Label("Observação (opcional)"), campoTexto(observacao));
        if (confirmarFormulario("Inventário de " + insumo.nome(), campos)) {
            modelo.inventario(insumo, contado.get(), observacao.get());
        }
    }

    private void extrato(Insumo insumo) {
        modelo.movimentos(insumo, movimentos -> {
            TableView<MovimentoEstoque> linhas =
                    new TableView<>(javafx.collections.FXCollections.observableArrayList(movimentos));
            String sigla = insumo.unidade().sigla();
            linhas.getColumns()
                    .addAll(List.of(
                            coluna("Quando", m -> Formatos.dataHora(m.registradoEm())),
                            coluna("Tipo", m -> switch (m.tipo()) {
                                case ENTRADA -> "Entrada";
                                case PRODUCAO -> "Produção";
                                case ESTORNO_PRODUCAO -> "Produção cancelada";
                                case AJUSTE -> "Inventário";
                            }),
                            coluna("Quantidade", m -> Formatos.quantidade(m.quantidade(), sigla)),
                            coluna("Valor", m -> Formatos.dinheiro(m.valor())),
                            coluna("Saldo", m -> Formatos.quantidade(m.saldoApos(), sigla)),
                            coluna("Custo médio", m -> Formatos.custo(m.custoMedioApos())),
                            coluna(
                                    "Descrição",
                                    m -> Optional.ofNullable(m.descricao()).orElse("")),
                            coluna("Operador", MovimentoEstoque::operador)));
            linhas.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
            linhas.setPlaceholder(new Label("Sem movimentos."));
            linhas.setPrefSize(900, 420);
            confirmarFormulario("Extrato de " + insumo.nome() + " (mais recentes primeiro)", linhas);
        });
    }

    private Optional<Insumo> selecionado() {
        Insumo insumo = tabela.getSelectionModel().getSelectedItem();
        if (insumo == null) {
            modelo.mensagemProperty().set("Selecione um insumo na lista.");
        }
        return Optional.ofNullable(insumo);
    }
}
