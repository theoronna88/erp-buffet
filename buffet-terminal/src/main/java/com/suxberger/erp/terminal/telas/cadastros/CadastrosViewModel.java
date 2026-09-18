package com.suxberger.erp.terminal.telas.cadastros;

import com.suxberger.erp.contrato.catalogo.Categoria;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.SalvarCategoria;
import com.suxberger.erp.contrato.catalogo.SalvarProduto;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** Cadastros (seção 11.4 do plano): categorias e produtos por quilo e unitários. */
public class CadastrosViewModel {

    private final ServicoDeCadastros servico;
    private final Tarefas tarefas;
    private final TratamentoDeErros erros;

    private final ObservableList<Categoria> categorias = FXCollections.observableArrayList();
    private final ObservableList<Produto> produtos = FXCollections.observableArrayList();
    private final StringProperty mensagem = new SimpleStringProperty("");

    public CadastrosViewModel(ServicoDeCadastros servico, Tarefas tarefas, TratamentoDeErros erros) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.erros = erros;
    }

    public void carregar() {
        tarefas.executar(
                () -> new Catalogo(servico.categorias(), servico.produtos()),
                catalogo -> {
                    categorias.setAll(catalogo.categorias());
                    produtos.setAll(catalogo.produtos());
                },
                this::falhou);
    }

    public void salvarProduto(FormularioDeProduto formulario) {
        SalvarProduto dados;
        try {
            dados = formulario.paraSalvar();
        } catch (IllegalArgumentException e) {
            mensagem.set(e.getMessage());
            return;
        }
        tarefas.executar(
                () -> servico.salvarProduto(formulario.id(), dados),
                salvo -> {
                    mensagem.set("Produto \"" + salvo.nome() + "\" salvo.");
                    carregar();
                },
                this::falhou);
    }

    /** Ativa ou desativa (produto não é apagado: itens já vendidos continuam apontando para ele). */
    public void alternarAtivo(Produto produto) {
        SalvarProduto dados = new SalvarProduto(
                produto.nome(),
                produto.categoriaId(),
                produto.tipo(),
                produto.preco(),
                produto.codigoBarras(),
                !produto.ativo());
        tarefas.executar(
                () -> servico.salvarProduto(Optional.of(produto.id()), dados),
                salvo -> {
                    mensagem.set("Produto \"" + salvo.nome() + "\" " + (salvo.ativo() ? "ativado." : "desativado."));
                    carregar();
                },
                this::falhou);
    }

    public void salvarCategoria(Optional<UUID> id, String nome, String ordem) {
        int posicao;
        try {
            posicao = ordem == null || ordem.isBlank() ? 0 : Integer.parseInt(ordem.strip());
        } catch (NumberFormatException e) {
            mensagem.set("A ordem precisa ser um número.");
            return;
        }
        if (nome == null || nome.isBlank()) {
            mensagem.set("Informe o nome da categoria.");
            return;
        }
        SalvarCategoria dados = new SalvarCategoria(nome.strip(), posicao);
        tarefas.executar(
                () -> servico.salvarCategoria(id, dados),
                salva -> {
                    mensagem.set("Categoria \"" + salva.nome() + "\" salva.");
                    carregar();
                },
                this::falhou);
    }

    public String nomeDaCategoria(UUID id) {
        return categorias.stream()
                .filter(c -> c.id().equals(id))
                .map(Categoria::nome)
                .findFirst()
                .orElse("—");
    }

    private void falhou(Throwable erro) {
        erros.tratar(erro).ifPresent(mensagem::set);
    }

    public ObservableList<Categoria> categorias() {
        return categorias;
    }

    public ObservableList<Produto> produtos() {
        return produtos;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    private record Catalogo(List<Categoria> categorias, List<Produto> produtos) {}
}
