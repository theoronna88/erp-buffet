package com.suxberger.erp.terminal.telas.cadastros;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.catalogo.Categoria;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.SalvarCategoria;
import com.suxberger.erp.contrato.catalogo.SalvarProduto;
import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CadastrosViewModelTest {

    private static final Categoria PRATOS = new Categoria(UUID.randomUUID(), "Pratos", 1);
    private static final Produto BUFFET = new Produto(
            UUID.randomUUID(),
            "Buffet por quilo",
            PRATOS.id(),
            TipoProduto.POR_QUILO,
            new BigDecimal("69.90"),
            null,
            true);

    private final List<Object> salvos = new ArrayList<>();
    private final List<Optional<UUID>> ids = new ArrayList<>();

    private final ServicoDeCadastros servico = new ServicoDeCadastros() {
        @Override
        public List<Categoria> categorias() {
            return List.of(PRATOS);
        }

        @Override
        public Categoria salvarCategoria(Optional<UUID> id, SalvarCategoria dados) {
            ids.add(id);
            salvos.add(dados);
            return new Categoria(id.orElseGet(UUID::randomUUID), dados.nome(), dados.ordem());
        }

        @Override
        public List<Produto> produtos() {
            return List.of(BUFFET);
        }

        @Override
        public Produto salvarProduto(Optional<UUID> id, SalvarProduto dados) {
            ids.add(id);
            salvos.add(dados);
            return new Produto(
                    id.orElseGet(UUID::randomUUID),
                    dados.nome(),
                    dados.categoriaId(),
                    dados.tipo(),
                    dados.preco(),
                    dados.codigoBarras(),
                    dados.ativo());
        }
    };

    private final CadastrosViewModel modelo =
            new CadastrosViewModel(servico, Tarefas.sincronas(), TratamentoDeErros.soMensagens());

    @Test
    void carregaCategoriasEProdutos() {
        modelo.carregar();

        assertThat(modelo.categorias()).containsExactly(PRATOS);
        assertThat(modelo.produtos()).containsExactly(BUFFET);
        assertThat(modelo.nomeDaCategoria(PRATOS.id())).isEqualTo("Pratos");
    }

    @Test
    void novoProdutoComPrecoEmFormatoBrasileiro() {
        FormularioDeProduto formulario = new FormularioDeProduto();
        formulario.nome.set("  Refrigerante lata ");
        formulario.categoria.set(PRATOS);
        formulario.tipo.set(TipoProduto.UNITARIO);
        formulario.preco.set("6,50");

        modelo.salvarProduto(formulario);

        assertThat(ids).containsExactly(Optional.empty());
        assertThat(salvos)
                .containsExactly(new SalvarProduto(
                        "Refrigerante lata", PRATOS.id(), TipoProduto.UNITARIO, new BigDecimal("6.50"), null, true));
        assertThat(modelo.mensagemProperty().get()).contains("salvo");
    }

    @Test
    void edicaoPreservaOIdECarregaOsCampos() {
        FormularioDeProduto formulario = new FormularioDeProduto();
        formulario.carregar(BUFFET, List.of(PRATOS));

        assertThat(formulario.preco.get()).isEqualTo("69,90");
        assertThat(formulario.categoria.get()).isEqualTo(PRATOS);

        formulario.preco.set("72,00");
        modelo.salvarProduto(formulario);

        assertThat(ids).containsExactly(Optional.of(BUFFET.id()));
        assertThat(((SalvarProduto) salvos.getFirst()).preco()).isEqualByComparingTo("72.00");
    }

    @Test
    void formularioIncompletoNaoVaiAoServidor() {
        FormularioDeProduto formulario = new FormularioDeProduto();
        formulario.nome.set("Sem categoria");
        formulario.preco.set("1,00");

        modelo.salvarProduto(formulario);

        assertThat(salvos).isEmpty();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("Escolha a categoria.");
    }

    @Test
    void desativarNaoApagaOProduto() {
        modelo.alternarAtivo(BUFFET);

        assertThat(ids).containsExactly(Optional.of(BUFFET.id()));
        assertThat(((SalvarProduto) salvos.getFirst()).ativo()).isFalse();
        assertThat(modelo.mensagemProperty().get()).contains("desativado");
    }

    @Test
    void categoriaComOrdemInvalidaNaoVaiAoServidor() {
        modelo.salvarCategoria(Optional.empty(), "Bebidas", "dois");

        assertThat(salvos).isEmpty();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("A ordem precisa ser um número.");

        modelo.salvarCategoria(Optional.empty(), "Bebidas", "2");
        assertThat(salvos).containsExactly(new SalvarCategoria("Bebidas", 2));
    }
}
