package com.suxberger.erp.terminal.telas.terminais;

import com.suxberger.erp.contrato.acesso.CodigoPareamento;
import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.TipoBalanca;
import com.suxberger.erp.contrato.hardware.TipoImpressora;
import com.suxberger.erp.terminal.navegacao.Tela;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Tela "Terminais e hardware": terminais (pareamento, revogação, configuração) e impressoras cadastradas. */
public class TelaTerminais implements Tela {

    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM HH:mm:ss").withZone(ZoneId.of("America/Sao_Paulo"));

    private final TerminaisViewModel modelo;
    private final BorderPane raiz = new BorderPane();
    private final TableView<Terminal> tabelaTerminais = new TableView<>();
    private final TableView<Impressora> tabelaImpressoras = new TableView<>();

    public TelaTerminais(TerminaisViewModel modelo) {
        this.modelo = modelo;
        TabPane abas = new TabPane(new Tab("Terminais", abaTerminais()), new Tab("Impressoras", abaImpressoras()));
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

    private Node abaTerminais() {
        tabelaTerminais.setItems(modelo.terminais());
        tabelaTerminais
                .getColumns()
                .addAll(List.of(
                        coluna("Nome", Terminal::nome),
                        coluna("Situação", t -> t.ativo() ? "Ativo" : "Revogado"),
                        coluna(
                                "Último contato",
                                t -> t.ultimoContatoEm() == null ? "—" : DATA_HORA.format(t.ultimoContatoEm())),
                        coluna("Versão", t -> Optional.ofNullable(t.versaoApp()).orElse("—")),
                        coluna("Balança", t -> t.configuracao().balanca().tipo().name())));
        tabelaTerminais.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        Button novo = new Button("Gerar código de pareamento");
        novo.setOnAction(
                e -> pedirNome().ifPresent(nome -> modelo.gerarCodigo(nome, Optional.empty(), this::mostrarCodigo)));
        Button substituir = new Button("Substituir máquina");
        substituir.setOnAction(e ->
                selecionado().ifPresent(t -> modelo.gerarCodigo(t.nome(), Optional.of(t.id()), this::mostrarCodigo)));
        Button configurar = new Button("Configurar");
        configurar.getStyleClass().add("accent");
        configurar.setOnAction(e -> selecionado().ifPresent(this::editarTerminal));
        Button revogar = new Button("Revogar");
        revogar.getStyleClass().add("danger");
        revogar.setOnAction(e -> selecionado().ifPresent(t -> {
            if (confirmar("Revogar o terminal \"" + t.nome() + "\"? Ele precisará ser pareado de novo.")) {
                modelo.revogar(t);
            }
        }));
        Button atualizar = new Button("Atualizar");
        atualizar.setOnAction(e -> modelo.carregar());

        HBox acoes = new HBox(8, novo, substituir, configurar, revogar, atualizar);
        VBox conteudo = new VBox(8, acoes, tabelaTerminais);
        conteudo.setPadding(new Insets(12));
        return conteudo;
    }

    private Node abaImpressoras() {
        tabelaImpressoras.setItems(modelo.impressoras());
        tabelaImpressoras
                .getColumns()
                .addAll(List.of(
                        coluna("Nome", Impressora::nome),
                        coluna("Tipo", i -> descricao(i.tipo())),
                        coluna("Endereço", this::endereco),
                        coluna("Gaveta", i -> i.temGaveta() ? "Sim" : "Não"),
                        coluna("Situação", i -> i.ativa() ? "Ativa" : "Inativa")));
        tabelaImpressoras.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        Button nova = new Button("Nova impressora");
        nova.setOnAction(e -> editarImpressora(Optional.empty()));
        Button editar = new Button("Editar");
        editar.setOnAction(
                e -> Optional.ofNullable(tabelaImpressoras.getSelectionModel().getSelectedItem())
                        .ifPresent(i -> editarImpressora(Optional.of(i))));
        Button excluir = new Button("Excluir");
        excluir.getStyleClass().add("danger");
        excluir.setOnAction(
                e -> Optional.ofNullable(tabelaImpressoras.getSelectionModel().getSelectedItem())
                        .filter(i -> confirmar("Excluir a impressora \"" + i.nome() + "\"?"))
                        .ifPresent(modelo::excluirImpressora));

        VBox conteudo = new VBox(8, new HBox(8, nova, editar, excluir), tabelaImpressoras);
        conteudo.setPadding(new Insets(12));
        return conteudo;
    }

    private void editarTerminal(Terminal terminal) {
        modelo.impressorasDoTerminal(terminal, disponiveis -> {
            FormularioDeTerminal formulario = new FormularioDeTerminal();
            formulario.carregar(terminal, disponiveis);
            List<Impressora> termicas =
                    disponiveis.stream().filter(i -> i.tipo().termica()).toList();
            List<Impressora> a4 = disponiveis.stream()
                    .filter(i -> i.tipo() == TipoImpressora.A4)
                    .toList();

            GridPane campos = grade();
            int linha = 0;
            campos.addRow(linha++, new Label("Nome"), campoTexto(formulario.nome));
            campos.addRow(linha++, new Label("Tela inicial"), escolha(TelaInicial.values(), formulario.telaInicial));
            campos.addRow(linha++, secao("Balança"));
            campos.addRow(linha++, new Label("Tipo"), escolha(TipoBalanca.values(), formulario.tipoBalanca));
            ComboBox<String> porta = new ComboBox<>(FXCollections.observableArrayList(
                    terminal.hardwareDetectado().portasSeriais()));
            porta.setEditable(true);
            porta.valueProperty().bindBidirectional(formulario.portaBalanca);
            campos.addRow(linha++, new Label("Porta serial"), porta);
            campos.addRow(linha++, new Label("Velocidade (baud)"), campoTexto(formulario.baud));
            campos.addRow(linha++, new Label("Peso mínimo (g)"), campoTexto(formulario.pesoMinimo));
            campos.addRow(linha++, new Label("Leituras estáveis"), campoTexto(formulario.leiturasEstaveis));
            campos.addRow(linha++, new Label("Lançamento automático"), marcador(formulario.lancamentoAutomatico));
            campos.addRow(linha++, new Label("Pesos simulados (g)"), campoTexto(formulario.pesosSimulados));
            campos.addRow(linha++, secao("Impressão"));
            campos.addRow(linha++, new Label("Comprovante"), impressora(termicas, formulario.comprovante));
            campos.addRow(linha++, new Label("Ticket de pesagem"), impressora(termicas, formulario.ticketPesagem));
            campos.addRow(linha++, new Label("Documento A4"), impressora(a4, formulario.documentoA4));
            campos.addRow(
                    linha++,
                    new Label("Gaveta ligada em"),
                    impressora(termicas.stream().filter(Impressora::temGaveta).toList(), formulario.gaveta));
            campos.addRow(linha++, secao("Tela"));
            campos.addRow(linha++, new Label("Tela cheia"), marcador(formulario.telaCheia));
            campos.addRow(linha, new Label("Bloqueio por inatividade (s)"), campoTexto(formulario.bloqueioSegundos));

            Dialog<ButtonType> dialogo = dialogo("Configurar \"" + terminal.nome() + "\"", campos);
            if (dialogo.showAndWait().filter(ButtonType.OK::equals).isPresent()) {
                modelo.salvarTerminal(terminal, formulario, () -> {});
            }
        });
    }

    private void editarImpressora(Optional<Impressora> existente) {
        FormularioDeImpressora formulario = new FormularioDeImpressora();
        existente.ifPresent(i -> formulario.carregar(i, modelo.terminais()));

        GridPane campos = grade();
        ComboBox<Terminal> terminal = new ComboBox<>(modelo.terminais().filtered(Terminal::ativo));
        terminal.setConverter(conversor(Terminal::nome));
        terminal.valueProperty().bindBidirectional(formulario.terminal);
        ComboBox<String> portaSerial = new ComboBox<>();
        portaSerial.setEditable(true);
        portaSerial.valueProperty().bindBidirectional(formulario.portaSerial);
        terminal.valueProperty()
                .addListener((obs, antes, agora) -> portaSerial.setItems(FXCollections.observableArrayList(
                        agora == null ? List.of() : agora.hardwareDetectado().portasSeriais())));

        int linha = 0;
        campos.addRow(linha++, new Label("Nome"), campoTexto(formulario.nome));
        ComboBox<TipoImpressora> tipo = escolha(TipoImpressora.values(), formulario.tipo);
        tipo.setConverter(conversor(TelaTerminais::descricao));
        campos.addRow(linha++, new Label("Tipo"), tipo);
        campos.addRow(linha++, new Label("Ativa"), marcador(formulario.ativa));
        List<Node> soRede = new ArrayList<>();
        List<Node> soSerial = new ArrayList<>();
        List<Node> soTermica = new ArrayList<>();
        linha = linhaCondicional(campos, linha, "IP fixo", campoTexto(formulario.ip), soRede);
        linha = linhaCondicional(campos, linha, "Porta TCP", campoTexto(formulario.porta), soRede);
        linha = linhaCondicional(campos, linha, "Ligada no terminal", terminal, soSerial);
        linha = linhaCondicional(campos, linha, "Porta COM", portaSerial, soSerial);
        linha = linhaCondicional(campos, linha, "Velocidade (baud)", campoTexto(formulario.baud), soSerial);
        linha = linhaCondicional(campos, linha, "Colunas", campoTexto(formulario.colunas), soTermica);
        linha = linhaCondicional(campos, linha, "Cortar papel", marcador(formulario.cortarPapel), soTermica);
        linhaCondicional(campos, linha, "Tem gaveta", marcador(formulario.temGaveta), soTermica);
        Runnable ajustar = () -> {
            TipoImpressora atual = formulario.tipo.get();
            soRede.forEach(n -> n.setVisible(atual != TipoImpressora.TERMICA_SERIAL));
            soSerial.forEach(n -> n.setVisible(atual == TipoImpressora.TERMICA_SERIAL));
            soTermica.forEach(n -> n.setVisible(atual.termica()));
        };
        formulario.tipo.addListener((obs, antes, agora) -> ajustar.run());
        ajustar.run();

        Dialog<ButtonType> dialogo =
                dialogo(existente.map(i -> "Editar \"" + i.nome() + "\"").orElse("Nova impressora"), campos);
        if (dialogo.showAndWait().filter(ButtonType.OK::equals).isPresent()) {
            modelo.salvarImpressora(formulario, () -> {});
        }
    }

    private void mostrarCodigo(CodigoPareamento codigo) {
        Label rotulo = new Label(codigo.codigo());
        rotulo.getStyleClass().add("codigo-pareamento");
        VBox conteudo = new VBox(
                12,
                new Label("Digite este código na tela de pareamento do terminal:"),
                rotulo,
                new Label("Válido até " + DATA_HORA.format(codigo.expiraEm()) + ", uma única vez."));
        Alert alerta = new Alert(Alert.AlertType.INFORMATION);
        alerta.setHeaderText("Código de pareamento");
        alerta.getDialogPane().setContent(conteudo);
        alerta.showAndWait();
        modelo.carregar();
    }

    private Optional<String> pedirNome() {
        TextInputDialog dialogo = new TextInputDialog();
        dialogo.setHeaderText("Nome do novo terminal (ex.: Caixa 2)");
        return dialogo.showAndWait().map(String::strip).filter(n -> !n.isEmpty());
    }

    private Optional<Terminal> selecionado() {
        Terminal terminal = tabelaTerminais.getSelectionModel().getSelectedItem();
        if (terminal == null) {
            modelo.mensagemProperty().set("Selecione um terminal na lista.");
        }
        return Optional.ofNullable(terminal);
    }

    private static boolean confirmar(String pergunta) {
        return new Alert(Alert.AlertType.CONFIRMATION, pergunta, ButtonType.YES, ButtonType.NO)
                .showAndWait()
                .filter(ButtonType.YES::equals)
                .isPresent();
    }

    private static Dialog<ButtonType> dialogo(String titulo, GridPane campos) {
        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle(titulo);
        dialogo.setHeaderText(titulo);
        ScrollPane rolagem = new ScrollPane(campos);
        rolagem.setFitToWidth(true);
        rolagem.setPrefViewportHeight(520);
        dialogo.getDialogPane().setContent(rolagem);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        return dialogo;
    }

    private static GridPane grade() {
        GridPane grade = new GridPane();
        grade.setHgap(12);
        grade.setVgap(8);
        grade.setPadding(new Insets(8));
        return grade;
    }

    private static int linhaCondicional(GridPane grade, int linha, String rotulo, Node campo, List<Node> grupo) {
        Label texto = new Label(rotulo);
        grade.addRow(linha, texto, campo);
        grupo.add(texto);
        grupo.add(campo);
        texto.managedProperty().bind(texto.visibleProperty());
        campo.managedProperty().bind(campo.visibleProperty());
        return linha + 1;
    }

    private static Label secao(String titulo) {
        Label rotulo = new Label(titulo);
        rotulo.getStyleClass().add("secao");
        return rotulo;
    }

    private static TextField campoTexto(javafx.beans.property.StringProperty propriedade) {
        TextField campo = new TextField();
        campo.textProperty().bindBidirectional(propriedade);
        return campo;
    }

    private static CheckBox marcador(javafx.beans.property.BooleanProperty propriedade) {
        CheckBox marcador = new CheckBox();
        marcador.selectedProperty().bindBidirectional(propriedade);
        return marcador;
    }

    private static <T> ComboBox<T> escolha(T[] opcoes, javafx.beans.property.ObjectProperty<T> propriedade) {
        ComboBox<T> caixa = new ComboBox<>(FXCollections.observableArrayList(opcoes));
        caixa.valueProperty().bindBidirectional(propriedade);
        return caixa;
    }

    /** Lista de impressoras com a opção "(nenhuma)", representada por {@code null}. */
    private static ComboBox<Impressora> impressora(
            List<Impressora> opcoes, javafx.beans.property.ObjectProperty<Impressora> propriedade) {
        List<Impressora> comNenhuma = new ArrayList<>();
        comNenhuma.add(null);
        comNenhuma.addAll(opcoes);
        ComboBox<Impressora> caixa = new ComboBox<>(FXCollections.observableArrayList(comNenhuma));
        caixa.setConverter(conversor(i -> i == null ? "(nenhuma)" : i.nome()));
        caixa.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Impressora item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(item == null ? "(nenhuma)" : item.nome());
            }
        });
        caixa.valueProperty().bindBidirectional(propriedade);
        return caixa;
    }

    private static <T> StringConverter<T> conversor(Function<T, String> texto) {
        return new StringConverter<>() {
            @Override
            public String toString(T objeto) {
                return objeto == null ? "(nenhuma)" : texto.apply(objeto);
            }

            @Override
            public T fromString(String texto) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private static <T> TableColumn<T, String> coluna(String titulo, Function<T, String> valor) {
        TableColumn<T, String> coluna = new TableColumn<>(titulo);
        coluna.setCellValueFactory(c -> new ReadOnlyStringWrapper(valor.apply(c.getValue())));
        return coluna;
    }

    private String endereco(Impressora impressora) {
        return switch (impressora.tipo()) {
            case TERMICA_REDE -> impressora.ip() + ":" + impressora.porta();
            case A4 -> impressora.ip();
            case TERMICA_SERIAL ->
                impressora.portaSerial() + " em "
                        + modelo.terminais().stream()
                                .filter(t -> t.id().equals(impressora.terminalId()))
                                .map(Terminal::nome)
                                .findFirst()
                                .orElse("?");
        };
    }

    static String descricao(TipoImpressora tipo) {
        return switch (tipo) {
            case TERMICA_REDE -> "Térmica de rede";
            case TERMICA_SERIAL -> "Térmica USB (porta COM)";
            case A4 -> "A4";
        };
    }
}
