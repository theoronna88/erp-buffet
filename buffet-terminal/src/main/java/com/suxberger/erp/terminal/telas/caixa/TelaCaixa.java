package com.suxberger.erp.terminal.telas.caixa;

import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.contrato.financeiro.StatusSessaoCaixa;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ComandaResumo;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.ItemComanda;
import com.suxberger.erp.contrato.vendas.Pagamento;
import com.suxberger.erp.terminal.impressao.Layouts;
import com.suxberger.erp.terminal.navegacao.Tela;
import com.suxberger.erp.terminal.telas.comum.Dialogos;
import com.suxberger.erp.terminal.ui.Formatos;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Tela de caixa: sessão e comandas abertas à esquerda, a comanda no centro e pagamento/fechamento à direita. Atalhos:
 * F1 Dinheiro, F2 Crédito, F3 Débito, F4 Pix, F5 Voucher, F12 Fechar.
 */
public class TelaCaixa implements Tela {

    private static final List<FormaPagamento> ATALHOS = List.of(
            FormaPagamento.DINHEIRO,
            FormaPagamento.CREDITO,
            FormaPagamento.DEBITO,
            FormaPagamento.PIX,
            FormaPagamento.VOUCHER);

    private final CaixaViewModel modelo;
    private final List<Runnable> aoSair = new ArrayList<>();
    private final BorderPane raiz = new BorderPane();
    private final TextField campoComanda = new TextField();
    private final ListView<ItemComanda> itens = new ListView<>();
    private final ListView<Pagamento> pagamentos = new ListView<>();
    private final EventHandler<KeyEvent> atalhos = this::atalho;

    public TelaCaixa(CaixaViewModel modelo) {
        this.modelo = modelo;
        raiz.getStyleClass().add("tela-caixa");
        // Nada da operação funciona antes de abrir o caixa com o fundo de troco confirmado.
        BorderPane operacao = new BorderPane();
        operacao.setLeft(lateral());
        operacao.setCenter(centro());
        operacao.setRight(pagamento());
        operacao.disableProperty()
                .bind(Bindings.createBooleanBinding(
                        () -> modelo.sessaoCaixaProperty().get() == null
                                || modelo.sessaoCaixaProperty().get().status() != StatusSessaoCaixa.ABERTA,
                        modelo.sessaoCaixaProperty()));
        raiz.setCenter(new StackPane(operacao, painelDeAbertura(), painelDeAprovacao()));
        // O caixa não bateu: o operador justifica (ou reconta).
        modelo.divergenciaProperty().addListener((obs, antes, conferencia) -> {
            if (conferencia != null) {
                Platform.runLater(() -> Dialogos.pedirJustificativaDeDivergencia(conferencia)
                        .ifPresentOrElse(modelo::fecharComJustificativa, modelo::cancelarFechamento));
            }
        });
        raiz.setBottom(mensagem());
        raiz.sceneProperty().addListener((obs, antes, agora) -> {
            if (antes != null) {
                antes.removeEventFilter(KeyEvent.KEY_PRESSED, atalhos);
            }
            if (agora != null) {
                agora.addEventFilter(KeyEvent.KEY_PRESSED, atalhos);
                Platform.runLater(campoComanda::requestFocus);
            }
        });
        modelo.carregar();
    }

    public void cancelarAoSair(Runnable cancelamento) {
        aoSair.add(cancelamento);
    }

    @Override
    public Node raiz() {
        return raiz;
    }

    @Override
    public void recarregar() {
        modelo.carregar();
    }

    @Override
    public void aoSair() {
        Scene cena = raiz.getScene();
        if (cena != null) {
            cena.removeEventFilter(KeyEvent.KEY_PRESSED, atalhos);
        }
        aoSair.forEach(Runnable::run);
        aoSair.clear();
    }

    // ---- lateral: sessão e comandas abertas ----

    private Node lateral() {
        Label situacao = new Label();
        situacao.setWrapText(true);
        situacao.getStyleClass().add("situacao-caixa");
        situacao.textProperty()
                .bind(Bindings.createStringBinding(
                        () -> descricao(modelo.sessaoCaixaProperty().get()), modelo.sessaoCaixaProperty()));

        Button sangria = new Button("Sangria");
        sangria.setOnAction(
                e -> Dialogos.pedirValorEMotivo("Sangria", "").ifPresent(v -> modelo.sangria(v.valor(), v.motivo())));
        Button suprimento = new Button("Suprimento");
        suprimento.setOnAction(e ->
                Dialogos.pedirValorEMotivo("Suprimento", "").ifPresent(v -> modelo.suprimento(v.valor(), v.motivo())));
        Button fechar = new Button("Fechar caixa");
        fechar.getStyleClass().add("danger");
        fechar.setOnAction(e ->
                Dialogos.pedirContagem(Arrays.asList(FormaPagamento.values())).ifPresent(modelo::fecharCaixa));
        Button reabrir = new Button("Reabrir comanda…");
        reabrir.setOnAction(e -> modelo.buscarFechadas(fechadas -> escolherParaReabrir(fechadas)
                .ifPresent(escolha -> modelo.reabrir(escolha.comanda(), escolha.motivo()))));
        HBox movimentos = new HBox(6, sangria, suprimento, reabrir, fechar);
        movimentos.visibleProperty().bind(modelo.sessaoCaixaProperty().isNotNull());
        movimentos.managedProperty().bind(movimentos.visibleProperty());

        ListView<ComandaResumo> abertas = new ListView<>(modelo.abertas());
        abertas.setCellFactory(l -> celula(c -> "Comanda " + c.numero() + "   " + Formatos.dinheiro(c.total()) + "   ("
                + c.quantidadeItens() + " itens)"));
        abertas.setOnMouseClicked(e -> {
            ComandaResumo escolhida = abertas.getSelectionModel().getSelectedItem();
            if (escolhida != null) {
                modelo.selecionar(escolhida);
            }
        });
        VBox.setVgrow(abertas, Priority.ALWAYS);

        VBox lateral = new VBox(10, secao("Caixa"), situacao, movimentos, secao("Comandas abertas"), abertas);
        lateral.setPadding(new Insets(12));
        lateral.setPrefWidth(320);
        return lateral;
    }

    // ---- abertura do caixa ----

    /** Por cima da operação enquanto o caixa estiver fechado: fundo de troco contado e confirmado. */
    private Node painelDeAbertura() {
        Label titulo = new Label("Caixa fechado");
        titulo.getStyleClass().add("titulo-tela");
        Label explicacao = new Label(
                "Conte o dinheiro da gaveta e informe o fundo de troco. Nenhuma operação é liberada antes da abertura.");
        explicacao.setWrapText(true);
        TextField fundo = new TextField();
        fundo.setPromptText("0,00");
        fundo.getStyleClass().add("campo-valor");
        Button abrir = new Button("Abrir caixa");
        abrir.getStyleClass().addAll("accent", "botao-grande");
        Runnable abrirComConfirmacao = () -> modelo.confirmacaoDeAbertura(fundo.getText())
                .filter(pergunta -> new Alert(Alert.AlertType.CONFIRMATION, pergunta, ButtonType.YES, ButtonType.NO)
                        .showAndWait()
                        .filter(ButtonType.YES::equals)
                        .isPresent())
                .ifPresent(confirmado -> {
                    modelo.abrirCaixa(fundo.getText());
                    fundo.clear();
                });
        abrir.setOnAction(e -> abrirComConfirmacao.run());
        fundo.setOnAction(e -> abrirComConfirmacao.run());

        Label mensagem = new Label();
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.getStyleClass().add("mensagem-erro");
        mensagem.visibleProperty().bind(modelo.mensagemDeErroProperty());
        mensagem.setWrapText(true);

        VBox formulario = new VBox(12, titulo, explicacao, new Label("Fundo de troco (R$)"), fundo, abrir, mensagem);
        formulario.setMaxWidth(460);
        formulario.setMaxHeight(Region.USE_PREF_SIZE);
        formulario.getStyleClass().addAll("formulario", "painel-abertura");
        StackPane painel = new StackPane(formulario);
        painel.getStyleClass().add("fundo-abertura");
        painel.visibleProperty().bind(modelo.sessaoCaixaProperty().isNull().and(modelo.carregadoProperty()));
        painel.visibleProperty().addListener((obs, antes, visivel) -> {
            if (visivel) {
                Platform.runLater(fundo::requestFocus);
            } else {
                Platform.runLater(campoComanda::requestFocus);
            }
        });
        return painel;
    }

    // ---- fechamento que não bateu ----

    /** Enquanto o fechamento aguarda o gerente: o que foi contado, a justificativa e a decisão (com o PIN dele). */
    private Node painelDeAprovacao() {
        Label titulo = new Label("Fechamento aguardando aprovação do gerente");
        titulo.getStyleClass().add("titulo-tela");
        VBox quadro = new VBox();
        Label justificativa = new Label();
        justificativa.setWrapText(true);
        javafx.scene.control.TextArea parecer = new javafx.scene.control.TextArea();
        parecer.setPromptText("Justificativa (para aprovar) ou parecer do que foi feito (para corrigir). Obrigatório.");
        parecer.setPrefRowCount(3);
        parecer.setWrapText(true);

        Button aprovar = new Button("Aprovar fechamento");
        aprovar.getStyleClass().add("accent");
        aprovar.setOnAction(
                e -> modelo.decidirFechamento(DecisaoFechamentoCaixa.APROVADO, parecer.getText(), Map.of()));
        Button corrigir = new Button("Não aprovar e corrigir contagem…");
        corrigir.getStyleClass().add("danger");
        corrigir.setOnAction(e -> {
            ConferenciaCaixa pendente = modelo.sessaoCaixaProperty().get().conferencia();
            Map<FormaPagamento, String> iniciais = new java.util.EnumMap<>(FormaPagamento.class);
            pendente.linhas().forEach(l -> iniciais.put(l.forma(), Formatos.valorEditavel(l.contado())));
            Dialogos.pedirContagem(
                            "Corrigir contagem",
                            "Informe a contagem correta de cada forma. A contagem do operador fica registrada.",
                            Arrays.asList(FormaPagamento.values()),
                            iniciais)
                    .ifPresent(contagem ->
                            modelo.decidirFechamento(DecisaoFechamentoCaixa.CORRIGIDO, parecer.getText(), contagem));
        });

        modelo.sessaoCaixaProperty().addListener((obs, antes, sessao) -> {
            quadro.getChildren().clear();
            parecer.clear();
            if (sessao != null && sessao.conferencia() != null) {
                quadro.getChildren().add(Dialogos.quadroDaConferencia(sessao.conferencia()));
                justificativa.setText("Operador: "
                        + Optional.ofNullable(sessao.conferencia().justificativa())
                                .orElse(""));
            }
        });

        Label mensagem = new Label();
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.setWrapText(true);
        mensagem.getStyleClass().add("mensagem-erro");

        VBox formulario = new VBox(
                12,
                titulo,
                new Label("O caixa não bateu. Um gerente precisa aprovar, ou corrigir a contagem, com a senha dele."),
                quadro,
                justificativa,
                parecer,
                new HBox(8, aprovar, corrigir),
                mensagem);
        formulario.setMaxWidth(640);
        formulario.setMaxHeight(Region.USE_PREF_SIZE);
        formulario.getStyleClass().addAll("formulario", "painel-abertura");
        StackPane painel = new StackPane(formulario);
        painel.getStyleClass().add("fundo-abertura");
        painel.visibleProperty()
                .bind(Bindings.createBooleanBinding(
                        () -> modelo.sessaoCaixaProperty().get() != null
                                && modelo.sessaoCaixaProperty().get().status()
                                        == StatusSessaoCaixa.AGUARDANDO_APROVACAO,
                        modelo.sessaoCaixaProperty()));
        return painel;
    }

    // ---- centro: comanda ----

    private Node centro() {
        campoComanda.setPromptText("Leia ou digite a comanda");
        campoComanda.getStyleClass().add("campo-comanda");
        campoComanda.textProperty().bindBidirectional(modelo.numeroDigitadoProperty());
        campoComanda.setOnAction(e -> modelo.lerComanda());
        Label titulo = new Label();
        titulo.getStyleClass().add("comanda-atual");
        titulo.textProperty()
                .bind(Bindings.createStringBinding(
                        () -> modelo.comandaProperty().get() == null
                                ? "Nenhuma comanda"
                                : "Comanda " + modelo.comandaProperty().get().numero(),
                        modelo.comandaProperty()));
        HBox topo = new HBox(12, new Label("Comanda"), campoComanda, titulo);
        topo.setAlignment(Pos.CENTER_LEFT);

        itens.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(ItemComanda item, boolean vazio) {
                super.updateItem(item, vazio);
                getStyleClass().remove("item-cancelado");
                if (vazio || item == null) {
                    setText(null);
                    return;
                }
                String detalhe =
                        item.pesoGramas() != null ? Formatos.peso(item.pesoGramas()) : item.quantidade() + " un";
                setText(item.descricao() + "   " + detalhe + "   " + Formatos.dinheiro(item.valorTotal())
                        + (item.cancelado() ? "   (cancelado: " + item.motivoCancelamento() + ")" : ""));
                if (item.cancelado()) {
                    getStyleClass().add("item-cancelado");
                }
            }
        });
        VBox.setVgrow(itens, Priority.ALWAYS);
        Button cancelarItem = new Button("Cancelar item selecionado");
        cancelarItem.setOnAction(e -> {
            ItemComanda item = itens.getSelectionModel().getSelectedItem();
            if (item != null && !item.cancelado()) {
                Dialogos.pedirMotivo("Cancelar " + item.descricao()).ifPresent(m -> modelo.cancelarItem(item, m));
            }
        });

        pagamentos.setCellFactory(l -> celula(p -> Layouts.nomeDaForma(p.forma()) + "   "
                + Formatos.dinheiro(p.valor())
                + (p.valorRecebido() != null ? "   (recebido " + Formatos.dinheiro(p.valorRecebido()) + ")" : "")));
        pagamentos.setPrefHeight(110);
        Button removerPagamento = new Button("Remover pagamento");
        removerPagamento.setOnAction(e -> {
            Pagamento pagamento = pagamentos.getSelectionModel().getSelectedItem();
            if (pagamento != null) {
                modelo.removerPagamento(pagamento);
            }
        });

        modelo.comandaProperty().addListener((obs, antes, agora) -> {
            itens.setItems(FXCollections.observableArrayList(agora == null ? List.of() : agora.itens()));
            pagamentos.setItems(FXCollections.observableArrayList(agora == null ? List.of() : agora.pagamentos()));
        });

        VBox centro =
                new VBox(10, topo, itens, cancelarItem, totais(), secao("Pagamentos"), pagamentos, removerPagamento);
        centro.setPadding(new Insets(12));
        return centro;
    }

    private Node totais() {
        GridPane grade = new GridPane();
        grade.setHgap(24);
        grade.setVgap(4);
        String[] rotulos = {"Subtotal", "Desconto", "Total", "Pago", "Restante", "Troco"};
        List<Function<Comanda, BigDecimal>> valores = List.of(
                Comanda::subtotal,
                Comanda::desconto,
                Comanda::total,
                Comanda::totalPago,
                Comanda::restante,
                Comanda::troco);
        for (int i = 0; i < rotulos.length; i++) {
            Function<Comanda, BigDecimal> valor = valores.get(i);
            Label numero = new Label();
            numero.getStyleClass().add(i == 2 || i == 4 || i == 5 ? "total-grande" : "total");
            numero.textProperty()
                    .bind(Bindings.createStringBinding(
                            () -> modelo.comandaProperty().get() == null
                                    ? "—"
                                    : Formatos.dinheiro(
                                            valor.apply(modelo.comandaProperty().get())),
                            modelo.comandaProperty()));
            grade.add(new Label(rotulos[i]), (i % 3) * 2, i / 3);
            grade.add(numero, (i % 3) * 2 + 1, i / 3);
        }
        return grade;
    }

    // ---- direita: pagamento e fechamento ----

    private Node pagamento() {
        TextField valor = new TextField();
        valor.getStyleClass().add("campo-valor");
        valor.textProperty().bindBidirectional(modelo.valorPagamentoProperty());

        VBox formas = new VBox(6);
        for (int i = 0; i < ATALHOS.size(); i++) {
            FormaPagamento forma = ATALHOS.get(i);
            Button botao = new Button("F" + (i + 1) + "  " + Layouts.nomeDaForma(forma));
            botao.getStyleClass().add("botao-pagamento");
            botao.setMaxWidth(Double.MAX_VALUE);
            botao.setFocusTraversable(false);
            botao.setOnAction(e -> modelo.pagar(forma));
            formas.getChildren().add(botao);
        }

        TextField cpf = new TextField();
        cpf.setPromptText("CPF/CNPJ na nota (opcional)");
        cpf.textProperty().bindBidirectional(modelo.documentoProperty());
        CheckBox notaGrande = new CheckBox("Nota grande (NF-e)");
        notaGrande.selectedProperty().bindBidirectional(modelo.notaGrandeProperty());

        Button fechar = new Button("F12  Fechar comanda");
        fechar.getStyleClass().addAll("accent", "botao-grande");
        fechar.setMaxWidth(Double.MAX_VALUE);
        fechar.disableProperty().bind(modelo.ocupadoProperty());
        fechar.setOnAction(e -> modelo.fechar());

        Button desconto = new Button("Desconto…");
        desconto.setOnAction(e -> Dialogos.pedirValorEMotivo("Desconto", "")
                .ifPresent(v -> modelo.aplicarDesconto(v.valor(), v.motivo())));
        Button cancelar = new Button("Cancelar comanda…");
        cancelar.getStyleClass().add("danger");
        cancelar.setOnAction(e -> Dialogos.pedirMotivo("Cancelar comanda").ifPresent(modelo::cancelarComanda));
        Button conferencia = new Button("Imprimir conferência");
        conferencia.setOnAction(e -> modelo.imprimirConferencia());
        HBox outras = new HBox(6, desconto, cancelar);

        FlowPane rapidos = new FlowPane(6, 6);
        rapidos.setPrefWrapLength(300);
        Runnable montar = () -> {
            rapidos.getChildren().clear();
            for (Produto produto : modelo.produtosUnitarios()) {
                Button botao = new Button(produto.nome() + "\n" + Formatos.dinheiro(produto.preco()));
                botao.getStyleClass().add("botao-item-pequeno");
                botao.setFocusTraversable(false);
                botao.setOnAction(e -> modelo.lancarItem(produto));
                rapidos.getChildren().add(botao);
            }
        };
        modelo.produtosUnitarios().addListener((ListChangeListener<Produto>) m -> montar.run());

        VBox direita = new VBox(
                8,
                secao("Pagamento"),
                new Label("Valor (R$)"),
                valor,
                formas,
                cpf,
                notaGrande,
                fechar,
                outras,
                conferencia,
                secao("Itens rápidos"),
                rapidos);
        direita.setPadding(new Insets(12));
        direita.setPrefWidth(330);
        return direita;
    }

    private Node mensagem() {
        Label mensagem = new Label();
        mensagem.getStyleClass().add("mensagem-operacao");
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.setWrapText(true);
        mensagem.setMaxWidth(Double.MAX_VALUE);
        modelo.mensagemDeErroProperty().addListener((obs, antes, erro) -> {
            mensagem.getStyleClass().removeAll("mensagem-sucesso", "mensagem-erro");
            mensagem.getStyleClass().add(erro ? "mensagem-erro" : "mensagem-sucesso");
        });
        BorderPane.setMargin(mensagem, new Insets(0, 12, 12, 12));
        return mensagem;
    }

    private void atalho(KeyEvent evento) {
        KeyCode tecla = evento.getCode();
        int indice = List.of(KeyCode.F1, KeyCode.F2, KeyCode.F3, KeyCode.F4, KeyCode.F5)
                .indexOf(tecla);
        if (indice >= 0) {
            modelo.pagar(ATALHOS.get(indice));
            evento.consume();
        } else if (tecla == KeyCode.F12) {
            modelo.fechar();
            evento.consume();
        }
    }

    private static String descricao(SessaoCaixa sessao) {
        if (sessao == null) {
            return "Caixa fechado.";
        }
        return "Aberto às " + Formatos.hora(sessao.abertaEm()) + "\nFundo: " + Formatos.dinheiro(sessao.fundoTroco())
                + "\nVendas: " + Formatos.dinheiro(sessao.totalVendas()) + " (" + sessao.comandasFechadas()
                + " comandas)";
    }

    private static Label secao(String titulo) {
        Label rotulo = new Label(titulo);
        rotulo.getStyleClass().add("secao");
        return rotulo;
    }

    private static <T> ListCell<T> celula(Function<T, String> texto) {
        return new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio || item == null ? null : texto.apply(item));
            }
        };
    }

    @SuppressWarnings("unused")
    private static Map<String, String> nada() {
        return Map.of();
    }

    private record Reabertura(ComandaResumo comanda, String motivo) {}

    /** Escolha da comanda fechada nesta sessão e o motivo da reabertura. */
    private static Optional<Reabertura> escolherParaReabrir(List<ComandaResumo> fechadas) {
        ListView<ComandaResumo> lista = new ListView<>(FXCollections.observableArrayList(fechadas));
        lista.setCellFactory(l -> celula(c -> "Comanda " + c.numero() + "   " + Formatos.dinheiro(c.total())));
        lista.setPrefHeight(220);
        lista.getSelectionModel().selectFirst();
        TextField motivo = new TextField();
        motivo.setPromptText("Ex.: forma de pagamento errada (obrigatório)");
        Label aviso = new Label(
                "O recebimento é estornado no caixa e a nota desta venda é cancelada. Exige o PIN" + " de um gerente.");
        aviso.setWrapText(true);
        VBox conteudo = new VBox(
                8, new Label("Comandas fechadas nesta sessão de caixa"), lista, new Label("Motivo"), motivo, aviso);
        conteudo.setPrefWidth(460);
        javafx.scene.control.Dialog<ButtonType> dialogo = new javafx.scene.control.Dialog<>();
        dialogo.setTitle("Reabrir comanda");
        dialogo.setHeaderText("Reabrir comanda");
        dialogo.getDialogPane().setContent(conteudo);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        return dialogo.showAndWait()
                .filter(ButtonType.OK::equals)
                .filter(b -> lista.getSelectionModel().getSelectedItem() != null)
                .map(b -> new Reabertura(lista.getSelectionModel().getSelectedItem(), motivo.getText()));
    }
}
