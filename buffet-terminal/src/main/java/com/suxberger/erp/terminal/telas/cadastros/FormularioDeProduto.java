package com.suxberger.erp.terminal.telas.cadastros;

import com.suxberger.erp.contrato.catalogo.Categoria;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.SalvarProduto;
import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.terminal.ui.Formatos;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/** Campos do cadastro de produto. */
public class FormularioDeProduto {

    public final StringProperty nome = new SimpleStringProperty("");
    public final ObjectProperty<Categoria> categoria = new SimpleObjectProperty<>();
    public final ObjectProperty<TipoProduto> tipo = new SimpleObjectProperty<>(TipoProduto.UNITARIO);
    public final StringProperty preco = new SimpleStringProperty("");
    public final StringProperty codigoBarras = new SimpleStringProperty("");
    public final BooleanProperty ativo = new SimpleBooleanProperty(true);

    private Optional<UUID> id = Optional.empty();

    public Optional<UUID> id() {
        return id;
    }

    public void carregar(Produto produto, List<Categoria> categorias) {
        id = Optional.of(produto.id());
        nome.set(produto.nome());
        categoria.set(categorias.stream()
                .filter(c -> c.id().equals(produto.categoriaId()))
                .findFirst()
                .orElse(null));
        tipo.set(produto.tipo());
        preco.set(Formatos.valorEditavel(produto.preco()));
        codigoBarras.set(Optional.ofNullable(produto.codigoBarras()).orElse(""));
        ativo.set(produto.ativo());
    }

    /** @throws IllegalArgumentException com a mensagem ao operador */
    public SalvarProduto paraSalvar() {
        if (nome.get() == null || nome.get().isBlank()) {
            throw new IllegalArgumentException("Informe o nome do produto.");
        }
        if (categoria.get() == null) {
            throw new IllegalArgumentException("Escolha a categoria.");
        }
        return new SalvarProduto(
                nome.get().strip(),
                categoria.get().id(),
                tipo.get(),
                Formatos.lerValor(preco.get()),
                codigoBarras.get() == null || codigoBarras.get().isBlank()
                        ? null
                        : codigoBarras.get().strip(),
                ativo.get());
    }
}
