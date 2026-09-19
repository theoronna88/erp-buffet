package com.suxberger.erp.instalador.ui;

import com.suxberger.erp.instalador.Instalacao;
import com.suxberger.erp.instalador.Respostas;
import java.util.List;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** As páginas do assistente, trocadas conforme a etapa do {@link AssistenteViewModel}. */
public class TelaAssistente {

    private final AssistenteViewModel modelo;
    private final BorderPane raiz = new BorderPane();

    public TelaAssistente(AssistenteViewModel modelo) {
        this.modelo = modelo;
        Label titulo =
                new Label(modelo.atualizacao() ? "Atualizar o servidor ERP Buffet" : "Instalar o servidor ERP Buffet");
        titulo.getStyleClass().add("title-2");
        Label versao = new Label("versão " + modelo.versao());
        versao.getStyleClass().add("text-muted");
        HBox topo = new HBox(12, titulo, versao);
        topo.setAlignment(Pos.BASELINE_LEFT);
        topo.setPadding(new Insets(20, 24, 8, 24));
        raiz.setTop(topo);
        modelo.etapaProperty().addListener((obs, antes, agora) -> mostrar(agora));
        mostrar(modelo.etapaProperty().get());
    }

    public Node raiz() {
        return raiz;
    }

    private void mostrar(AssistenteViewModel.Etapa etapa) {
        Node pagina =
                switch (etapa) {
                    case BOAS_VINDAS -> boasVindas();
                    case PERGUNTAS -> perguntas();
                    case CONFIRMACAO -> confirmacao();
                    case INSTALANDO, FALHOU -> andamento(etapa == AssistenteViewModel.Etapa.FALHOU);
                    case CONCLUIDO -> concluido();
                };
        BorderPane.setMargin(pagina, new Insets(8, 24, 24, 24));
        raiz.setCenter(pagina);
    }

    private Node boasVindas() {
        Label texto = new Label(
                modelo.atualizacao()
                        ? "Este computador já tem o servidor instalado. A atualização troca só o programa do servidor:"
                                + " banco de dados, configuração e backups continuam como estão. Os terminais reconectam sozinhos."
                        : """
                        Este assistente instala o servidor do ERP Buffet neste computador:
                        • banco de dados PostgreSQL (acessível só por esta máquina, com senha gerada);
                        • o servidor como serviço do Windows, que inicia sozinho com a máquina;
                        • liberação da porta no firewall para os terminais;
                        • backup automático do banco em horários agendados.

                        Tenha em mãos: o nome do restaurante, a senha de instalação que você vai usar para
                        parear os terminais, o PIN do Administrador e o arquivo de licença enviado pela empresa.

                        Recomendado: nome fixo para esta máquina (ex.: BUFFET-SERVIDOR), SSD e nobreak.""");
        texto.setWrapText(true);
        Button comecar = new Button(modelo.atualizacao() ? "Atualizar" : "Começar");
        comecar.getStyleClass().add("accent");
        comecar.setDefaultButton(true);
        comecar.setOnAction(e -> modelo.comecar());
        return pagina(texto, rodape(comecar));
    }

    private Node perguntas() {
        GridPane campos = new GridPane();
        campos.setHgap(12);
        campos.setVgap(10);
        int linha = 0;
        campos.addRow(linha++, rotulo("Nome do restaurante"), texto(modelo.restaurante, "Ex.: Buffet da Ana"));
        campos.addRow(linha++, rotulo("Porta do servidor"), texto(modelo.porta, "8080"));
        campos.addRow(linha++, rotulo("Senha de instalação"), senha(modelo.senha, "Ao menos 8 caracteres"));
        campos.addRow(linha++, rotulo("Repita a senha"), senha(modelo.confirmacaoDaSenha, ""));
        campos.addRow(linha++, rotulo("PIN do Administrador"), senha(modelo.pin, "4 a 6 dígitos"));
        campos.addRow(linha++, rotulo("Repita o PIN"), senha(modelo.confirmacaoDoPin, ""));
        TextField licenca = texto(modelo.arquivoDeLicenca, "Arquivo .lic enviado pela empresa");
        Button procurar = new Button("Procurar…");
        procurar.setOnAction(e -> {
            javafx.stage.FileChooser escolha = new javafx.stage.FileChooser();
            escolha.setTitle("Arquivo de licença do ERP Buffet");
            escolha.getExtensionFilters()
                    .add(new javafx.stage.FileChooser.ExtensionFilter("Licença do ERP Buffet", "*.lic"));
            java.io.File arquivo = escolha.showOpenDialog(raiz.getScene().getWindow());
            if (arquivo != null) {
                modelo.arquivoDeLicenca.set(arquivo.getAbsolutePath());
            }
        });
        campos.addRow(linha++, rotulo("Licença"), new HBox(8, licenca, procurar));
        campos.addRow(
                linha++,
                rotulo("Backup diário às"),
                new HBox(
                        8,
                        texto(modelo.primeiroBackup, "15:30"),
                        new Label("e"),
                        texto(modelo.segundoBackup, "23:30")));
        campos.addRow(linha, rotulo("Guardar backups por (dias)"), texto(modelo.diasDeBackup, "30"));

        Label explicacao =
                new Label("A senha de instalação é pedida em cada terminal novo e fica com o técnico, não com a"
                        + " gerência. O PIN do Administrador é o primeiro acesso ao sistema (Gerente e Suporte).");
        explicacao.setWrapText(true);
        explicacao.getStyleClass().add("text-muted");

        Button voltar = new Button("Voltar");
        voltar.setOnAction(e -> modelo.voltar());
        Button avancar = new Button("Avançar");
        avancar.getStyleClass().add("accent");
        avancar.setDefaultButton(true);
        avancar.setOnAction(e -> modelo.conferir());
        return pagina(new VBox(14, campos, explicacao, erro()), rodape(voltar, avancar));
    }

    private Node confirmacao() {
        Respostas r = modelo.respostas();
        Label texto = new Label(
                modelo.atualizacao()
                        ? "Vai atualizar o servidor de \"" + r.restaurante() + "\" (porta " + r.porta()
                                + ") para a versão " + modelo.versao()
                                + ". O serviço fica parado por cerca de um minuto."
                        : """
                        Restaurante: %s
                        Porta do servidor: %d
                        Licença: %s
                        Backup diário: %s, guardado por %d dias

                        Programas em: %s
                        Dados, configuração, logs e backups em: %s
                        """.formatted(
                                        r.restaurante(),
                                        r.porta(),
                                        descricaoDaLicenca(),
                                        String.join(
                                                " e ",
                                                r.horariosDeBackup().stream()
                                                        .map(Object::toString)
                                                        .toList()),
                                        r.diasDeBackup(),
                                        modelo.pastas().programa(),
                                        modelo.pastas().dados()));
        texto.setWrapText(true);
        Button voltar = new Button("Voltar");
        voltar.setOnAction(e -> modelo.voltar());
        Button instalar = new Button(modelo.atualizacao() ? "Atualizar agora" : "Instalar");
        instalar.getStyleClass().add("accent");
        instalar.setDefaultButton(true);
        instalar.setOnAction(e -> modelo.instalar());
        return pagina(texto, rodape(voltar, instalar));
    }

    private Node andamento(boolean falhou) {
        ListView<AssistenteViewModel.LinhaDoPasso> lista = new ListView<>(modelo.passos());
        lista.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(AssistenteViewModel.LinhaDoPasso item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(
                        vazio || item == null
                                ? null
                                : switch (item.situacao()) {
                                            case PENDENTE -> "   ";
                                            case EXECUTANDO -> "…  ";
                                            case OK -> "✓  ";
                                            case FALHOU -> "✗  ";
                                        }
                                        + item.nome());
            }
        });
        lista.setPrefHeight(260);
        ListView<String> registro = new ListView<>(modelo.registro());
        registro.setPrefHeight(160);
        modelo.registro().addListener((javafx.collections.ListChangeListener<String>)
                c -> registro.scrollTo(modelo.registro().size() - 1));
        VBox conteudo = new VBox(10, lista, new Label("Detalhes"), registro);
        VBox.setVgrow(registro, Priority.ALWAYS);
        if (!falhou) {
            return pagina(conteudo, new HBox());
        }
        Label erro = new Label("A instalação parou: "
                + modelo.mensagemProperty().get()
                + "\nO registro completo está em " + modelo.pastaDosLogs().resolve("instalador.log")
                + ". Corrija e execute o instalador de novo.");
        erro.setWrapText(true);
        erro.getStyleClass().add("danger");
        Button fechar = new Button("Fechar");
        fechar.setOnAction(e -> javafx.application.Platform.exit());
        conteudo.getChildren().addFirst(erro);
        return pagina(conteudo, rodape(fechar));
    }

    private Node concluido() {
        Instalacao.Resumo resumo = modelo.resumoProperty().get();
        if (resumo.atualizacao()) {
            Label texto = new Label("Servidor atualizado para a versão " + modelo.versao()
                    + " e respondendo. Os terminais" + " reconectam sozinhos.");
            texto.setWrapText(true);
            Button fechar = new Button("Concluir");
            fechar.getStyleClass().add("accent");
            fechar.setOnAction(e -> javafx.application.Platform.exit());
            return pagina(texto, rodape(fechar));
        }
        GridPane dados = new GridPane();
        dados.setHgap(16);
        dados.setVgap(10);
        dados.addRow(0, rotulo("Nome do servidor"), destaque(resumo.nomeDaMaquina()));
        dados.addRow(1, rotulo("Porta"), destaque(String.valueOf(resumo.porta())));
        dados.addRow(2, rotulo("Senha de instalação"), destaque(resumo.senhaInstalacao()));
        Label texto = new Label("""
                Servidor instalado e respondendo.

                Para parear cada terminal: instale o aplicativo do terminal na máquina, abra e, na tela
                "Instalação do terminal", informe o nome do servidor%s e a senha de instalação.

                O primeiro acesso é com o PIN do Administrador. Troque-o na tela "Operadores e papéis"
                e cadastre os operadores do restaurante.

                Anote a senha de instalação: ela não fica gravada em nenhum arquivo legível.""".formatted(
                        resumo.porta() == Respostas.PORTA_PADRAO
                                ? ""
                                : " com a porta (" + resumo.nomeDaMaquina() + ":" + resumo.porta() + ")"));
        texto.setWrapText(true);
        Button copiar = new Button("Copiar nome e porta");
        copiar.setOnAction(e -> {
            ClipboardContent conteudo = new ClipboardContent();
            conteudo.putString(resumo.nomeDaMaquina() + ":" + resumo.porta());
            Clipboard.getSystemClipboard().setContent(conteudo);
        });
        Button fechar = new Button("Concluir");
        fechar.getStyleClass().add("accent");
        fechar.setOnAction(e -> javafx.application.Platform.exit());
        return pagina(new VBox(16, dados, texto), rodape(copiar, fechar));
    }

    private String descricaoDaLicenca() {
        com.suxberger.erp.licenca.Licenca licenca = modelo.licenca();
        return licenca == null
                ? ""
                : licenca.restaurante() + ", "
                        + (licenca.terminais() == 0 ? "terminais sem limite" : licenca.terminais() + " terminais")
                        + ", válida até "
                        + licenca.validaAte().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    private Node pagina(Node conteudo, Node rodape) {
        VBox pagina = new VBox(16, conteudo);
        VBox.setVgrow(conteudo, Priority.ALWAYS);
        Region espaco = new Region();
        VBox.setVgrow(espaco, Priority.ALWAYS);
        pagina.getChildren().addAll(espaco, rodape);
        return pagina;
    }

    private static HBox rodape(Button... botoes) {
        HBox rodape = new HBox(8);
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        rodape.getChildren().add(espaco);
        rodape.getChildren().addAll(List.of(botoes));
        return rodape;
    }

    private Label erro() {
        Label erro = new Label();
        erro.textProperty().bind(modelo.mensagemProperty());
        erro.getStyleClass().add("danger");
        erro.setWrapText(true);
        return erro;
    }

    private static Label rotulo(String texto) {
        return new Label(texto);
    }

    private static Label destaque(String texto) {
        Label rotulo = new Label(texto);
        rotulo.getStyleClass().add("title-3");
        return rotulo;
    }

    private static TextField texto(StringProperty propriedade, String dica) {
        TextField campo = new TextField();
        campo.textProperty().bindBidirectional(propriedade);
        campo.setPromptText(dica);
        campo.setPrefColumnCount(22);
        return campo;
    }

    private static PasswordField senha(StringProperty propriedade, String dica) {
        PasswordField campo = new PasswordField();
        campo.textProperty().bindBidirectional(propriedade);
        campo.setPromptText(dica);
        return campo;
    }
}
