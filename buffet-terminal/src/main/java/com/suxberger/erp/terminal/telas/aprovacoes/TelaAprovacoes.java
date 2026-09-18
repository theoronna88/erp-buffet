package com.suxberger.erp.terminal.telas.aprovacoes;

import static com.suxberger.erp.terminal.telas.comum.Componentes.coluna;
import static com.suxberger.erp.terminal.telas.comum.Componentes.secao;

import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.FechamentoAguardando;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.terminal.navegacao.Tela;
import com.suxberger.erp.terminal.telas.comum.Dialogos;
import com.suxberger.erp.terminal.ui.Formatos;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Fechamentos de caixa que não bateram: o gerente aprova (com justificativa) ou corrige (com parecer). */
public class TelaAprovacoes implements Tela {

    private static final DateTimeFormatter HORA =
            DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault());

    private final AprovacoesViewModel modelo;
    private final BorderPane raiz = new BorderPane();
    private final VBox detalhe = new VBox(10);
    private final TextArea parecer = new TextArea();
    private final List<Runnable> aoSair = new java.util.ArrayList<>();

    public TelaAprovacoes(AprovacoesViewModel modelo) {
        this.modelo = modelo;
        TableView<FechamentoAguardando> tabela = new TableView<>(modelo.aguardando());
        tabela.getColumns()
                .addAll(List.of(
                        coluna("Terminal", FechamentoAguardando::terminal),
                        coluna("Operador", FechamentoAguardando::operador),
                        coluna(
                                "Fechado em",
                                f -> f.sessao().fechadaEm() == null
                                        ? ""
                                        : HORA.format(f.sessao().fechadaEm())),
                        coluna(
                                "Diferença",
                                f -> Formatos.dinheiro(f.sessao().conferencia().diferencaTotal()))));
        tabela.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabela.setPlaceholder(new Label("Nenhum fechamento aguardando aprovação."));
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, antes, agora) -> {
            if (agora != null) {
                modelo.selecionadoProperty().set(agora);
            }
        });
        modelo.selecionadoProperty().addListener((obs, antes, agora) -> mostrar(agora));

        parecer.setPromptText("Justificativa (para aprovar) ou parecer do que foi feito (para corrigir). Obrigatório.");
        parecer.setPrefRowCount(3);
        parecer.setWrapText(true);

        VBox lista = new VBox(8, secao("Aguardando aprovação"), tabela);
        VBox.setVgrow(tabela, Priority.ALWAYS);
        lista.setPrefWidth(480);
        HBox corpo = new HBox(16, lista, detalhe);
        HBox.setHgrow(detalhe, Priority.ALWAYS);
        corpo.setPadding(new Insets(12));

        Label mensagem = new Label();
        mensagem.textProperty().bind(modelo.mensagemProperty());
        mensagem.getStyleClass().add("mensagem-status");
        mensagem.setWrapText(true);
        raiz.setCenter(corpo);
        raiz.setBottom(mensagem);
        BorderPane.setMargin(mensagem, new Insets(8));
        mostrar(null);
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

    public void cancelarAoSair(Runnable cancelamento) {
        aoSair.add(cancelamento);
    }

    @Override
    public void aoSair() {
        aoSair.forEach(Runnable::run);
        aoSair.clear();
    }

    private void mostrar(FechamentoAguardando fechamento) {
        if (fechamento == null) {
            detalhe.getChildren().setAll(new Label("Escolha um fechamento na lista."));
            return;
        }
        ConferenciaCaixa conferencia = fechamento.sessao().conferencia();
        Label quem = new Label(fechamento.terminal() + " — " + fechamento.operador() + " — "
                + conferencia.comandasFechadas() + " comandas");
        Label justificativa = new Label(conferencia.justificativa());
        justificativa.setWrapText(true);
        parecer.clear();

        Button aprovar = new Button("Aprovar fechamento");
        aprovar.getStyleClass().add("accent");
        aprovar.setOnAction(e -> modelo.aprovar(parecer.getText()));
        Button corrigir = new Button("Não aprovar e corrigir contagem…");
        corrigir.setOnAction(e -> {
            List<FormaPagamento> formas = conferencia.linhas().stream()
                    .map(ConferenciaCaixa.Linha::forma)
                    .toList();
            Map<FormaPagamento, String> iniciais = new EnumMap<>(FormaPagamento.class);
            conferencia.linhas().forEach(l -> iniciais.put(l.forma(), Formatos.valorEditavel(l.contado())));
            Dialogos.pedirContagem(
                            "Corrigir fechamento",
                            "Informe a contagem certa de cada forma de pagamento.",
                            formas,
                            iniciais)
                    .ifPresent(contagem -> modelo.corrigir(parecer.getText(), contagem));
        });

        detalhe.getChildren()
                .setAll(
                        quem,
                        Dialogos.quadroDaConferencia(conferencia),
                        secao("O que o operador disse"),
                        justificativa,
                        secao("Sua decisão"),
                        parecer,
                        new HBox(8, aprovar, corrigir));
    }
}
