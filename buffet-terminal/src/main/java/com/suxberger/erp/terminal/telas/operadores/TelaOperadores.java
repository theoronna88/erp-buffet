package com.suxberger.erp.terminal.telas.operadores;

import static com.suxberger.erp.terminal.telas.comum.Componentes.campoTexto;
import static com.suxberger.erp.terminal.telas.comum.Componentes.coluna;
import static com.suxberger.erp.terminal.telas.comum.Componentes.confirmar;
import static com.suxberger.erp.terminal.telas.comum.Componentes.confirmarFormulario;
import static com.suxberger.erp.terminal.telas.comum.Componentes.grade;
import static com.suxberger.erp.terminal.telas.comum.Componentes.marcador;
import static com.suxberger.erp.terminal.telas.comum.Componentes.secao;

import com.suxberger.erp.contrato.acesso.Operador;
import com.suxberger.erp.contrato.acesso.Papel;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.terminal.navegacao.Tela;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Operadores (nome, PIN, papéis) e papéis (pacotes de permissões). */
public class TelaOperadores implements Tela {

    private final OperadoresViewModel modelo;
    private final BorderPane raiz = new BorderPane();
    private final TableView<Operador> tabelaOperadores = new TableView<>();
    private final TableView<Papel> tabelaPapeis = new TableView<>();

    public TelaOperadores(OperadoresViewModel modelo) {
        this.modelo = modelo;
        TabPane abas = new TabPane();
        if (modelo.podeCadastrarOperadores()) {
            abas.getTabs().add(new Tab("Operadores", operadores()));
        }
        abas.getTabs().add(new Tab("Papéis", papeis()));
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

    private Node operadores() {
        tabelaOperadores.setItems(modelo.operadores());
        tabelaOperadores
                .getColumns()
                .addAll(List.of(
                        coluna("Nome", Operador::nome),
                        coluna("Papéis", modelo::nomesDosPapeis),
                        coluna("Situação", o -> o.ativo() ? "Ativo" : "Inativo")));
        tabelaOperadores.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabelaOperadores, Priority.ALWAYS);

        Button novo = new Button("Novo operador");
        novo.getStyleClass().add("accent");
        novo.setOnAction(e -> editarOperador(Optional.empty()));
        Button editar = new Button("Editar");
        editar.setOnAction(e -> selecionado(tabelaOperadores).ifPresent(o -> editarOperador(Optional.of(o))));
        tabelaOperadores.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                selecionado(tabelaOperadores).ifPresent(o -> editarOperador(Optional.of(o)));
            }
        });

        VBox conteudo = new VBox(8, new HBox(8, novo, editar), tabelaOperadores);
        conteudo.setPadding(new Insets(12));
        return conteudo;
    }

    private Node papeis() {
        tabelaPapeis.setItems(modelo.papeis());
        tabelaPapeis
                .getColumns()
                .addAll(List.of(
                        coluna("Nome", Papel::nome),
                        coluna("Permissões", p -> String.valueOf(p.permissoes().size())),
                        coluna("Tipo", p -> p.deSistema() ? "Padrão" : "Criado aqui")));
        tabelaPapeis.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox.setVgrow(tabelaPapeis, Priority.ALWAYS);

        HBox acoes = new HBox(8);
        if (modelo.podeEditarPapeis()) {
            Button novo = new Button("Novo papel");
            novo.getStyleClass().add("accent");
            novo.setOnAction(e -> editarPapel(Optional.empty()));
            Button editar = new Button("Editar");
            editar.setOnAction(e -> selecionado(tabelaPapeis).ifPresent(p -> editarPapel(Optional.of(p))));
            Button excluir = new Button("Excluir");
            excluir.setOnAction(e -> selecionado(tabelaPapeis)
                    .filter(p -> confirmar("Excluir o papel \"" + p.nome() + "\"?"))
                    .ifPresent(modelo::excluirPapel));
            acoes.getChildren().addAll(novo, editar, excluir);
        } else {
            acoes.getChildren().add(new Label("Só leitura: editar papéis exige a permissão \"Editar papéis\"."));
        }

        VBox conteudo = new VBox(8, acoes, tabelaPapeis);
        conteudo.setPadding(new Insets(12));
        return conteudo;
    }

    private void editarOperador(Optional<Operador> existente) {
        if (existente.filter(o -> !modelo.podeAlterar(o)).isPresent()) {
            modelo.mensagemProperty()
                    .set("Este operador tem permissões que você não tem; só quem as tem pode alterá-lo.");
            return;
        }
        StringProperty nome =
                new SimpleStringProperty(existente.map(Operador::nome).orElse(""));
        SimpleBooleanProperty ativo =
                new SimpleBooleanProperty(existente.map(Operador::ativo).orElse(true));
        PasswordField pin = new PasswordField();
        pin.setPromptText(existente.isPresent() ? "em branco: mantém o PIN atual" : "4 a 6 dígitos");

        Map<UUID, CheckBox> escolhas = new LinkedHashMap<>();
        VBox listaDePapeis = new VBox(6);
        for (Papel papel : modelo.papeis()) {
            CheckBox caixa = new CheckBox(papel.nome());
            caixa.setSelected(
                    existente.map(o -> o.papeis().contains(papel.id())).orElse(false));
            caixa.setDisable(!modelo.podeConceder(papel));
            escolhas.put(papel.id(), caixa);
            listaDePapeis.getChildren().add(caixa);
        }

        GridPane campos = grade();
        campos.addRow(0, new Label("Nome"), campoTexto(nome));
        campos.addRow(1, new Label("PIN"), pin);
        campos.addRow(2, new Label(""), marcador("Ativo (pode entrar no sistema)", ativo));
        VBox conteudo = new VBox(8, campos, secao("Papéis"), listaDePapeis);

        String titulo = existente.map(o -> "Editar \"" + o.nome() + "\"").orElse("Novo operador");
        if (confirmarFormulario(titulo, conteudo)) {
            Set<UUID> escolhidos = new HashSet<>();
            escolhas.forEach((id, caixa) -> {
                if (caixa.isSelected()) {
                    escolhidos.add(id);
                }
            });
            modelo.salvarOperador(existente.map(Operador::id), nome.get(), pin.getText(), ativo.get(), escolhidos);
        }
    }

    private void editarPapel(Optional<Papel> existente) {
        if (existente.filter(p -> !modelo.podeConceder(p)).isPresent()) {
            modelo.mensagemProperty().set("Este papel tem permissões que você não tem; só quem as tem pode alterá-lo.");
            return;
        }
        StringProperty nome =
                new SimpleStringProperty(existente.map(Papel::nome).orElse(""));
        Map<Permissao, CheckBox> escolhas = new LinkedHashMap<>();
        VBox lista = new VBox(6);
        for (Permissao permissao : Permissao.values()) {
            CheckBox caixa = new CheckBox(NomesDePermissao.nome(permissao));
            caixa.setSelected(
                    existente.map(p -> p.permissoes().contains(permissao)).orElse(false));
            caixa.setDisable(!modelo.podeConceder(permissao));
            escolhas.put(permissao, caixa);
            lista.getChildren().add(caixa);
        }
        GridPane campos = grade();
        campos.addRow(0, new Label("Nome"), campoTexto(nome));
        VBox conteudo = new VBox(8, campos, secao("Permissões"), lista);

        String titulo = existente.map(p -> "Editar papel \"" + p.nome() + "\"").orElse("Novo papel");
        if (confirmarFormulario(titulo, conteudo)) {
            Set<Permissao> escolhidas = EnumSet.noneOf(Permissao.class);
            escolhas.forEach((permissao, caixa) -> {
                if (caixa.isSelected()) {
                    escolhidas.add(permissao);
                }
            });
            modelo.salvarPapel(existente.map(Papel::id), nome.get(), escolhidas);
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
