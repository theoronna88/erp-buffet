package com.suxberger.erp.terminal.telas.comum;

import java.util.function.Function;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.util.StringConverter;

/** Peças de formulário e de tabela usadas pelas telas de gerência. */
public final class Componentes {

    private Componentes() {}

    public static TextField campoTexto(StringProperty propriedade) {
        TextField campo = new TextField();
        campo.textProperty().bindBidirectional(propriedade);
        return campo;
    }

    public static CheckBox marcador(String texto, BooleanProperty propriedade) {
        CheckBox marcador = new CheckBox(texto);
        marcador.selectedProperty().bindBidirectional(propriedade);
        return marcador;
    }

    public static <T> ComboBox<T> escolha(
            java.util.List<T> opcoes, ObjectProperty<T> propriedade, Function<T, String> texto) {
        ComboBox<T> caixa = new ComboBox<>(FXCollections.observableArrayList(opcoes));
        caixa.setConverter(conversor(texto));
        caixa.setCellFactory(l -> celula(texto));
        caixa.setButtonCell(celula(texto));
        caixa.valueProperty().bindBidirectional(propriedade);
        return caixa;
    }

    public static GridPane grade() {
        GridPane grade = new GridPane();
        grade.setHgap(12);
        grade.setVgap(8);
        grade.setPadding(new Insets(8));
        return grade;
    }

    public static Label secao(String titulo) {
        Label rotulo = new Label(titulo);
        rotulo.getStyleClass().add("secao");
        return rotulo;
    }

    /** Diálogo OK/Cancelar com o conteúdo rolável. {@code true} se confirmado. */
    public static boolean confirmarFormulario(String titulo, Node conteudo) {
        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle(titulo);
        dialogo.setHeaderText(titulo);
        ScrollPane rolagem = new ScrollPane(conteudo);
        rolagem.setFitToWidth(true);
        rolagem.setPrefViewportHeight(Math.min(560, conteudo.prefHeight(-1) + 20));
        dialogo.getDialogPane().setContent(rolagem);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        return dialogo.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    public static boolean confirmar(String pergunta) {
        return new Alert(Alert.AlertType.CONFIRMATION, pergunta, ButtonType.YES, ButtonType.NO)
                .showAndWait()
                .filter(ButtonType.YES::equals)
                .isPresent();
    }

    public static <T> TableColumn<T, String> coluna(String titulo, Function<T, String> valor) {
        TableColumn<T, String> coluna = new TableColumn<>(titulo);
        coluna.setCellValueFactory(c -> new ReadOnlyStringWrapper(valor.apply(c.getValue())));
        return coluna;
    }

    public static <T> StringConverter<T> conversor(Function<T, String> texto) {
        return new StringConverter<>() {
            @Override
            public String toString(T objeto) {
                return objeto == null ? "" : texto.apply(objeto);
            }

            @Override
            public T fromString(String texto) {
                throw new UnsupportedOperationException();
            }
        };
    }

    public static <T> ListCell<T> celula(Function<T, String> texto) {
        return new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean vazio) {
                super.updateItem(item, vazio);
                setText(vazio || item == null ? null : texto.apply(item));
            }
        };
    }
}
