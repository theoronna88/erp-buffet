package com.suxberger.erp.servidor.vendas.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.contrato.vendas.TipoItem;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** Invariantes da comanda, sem Spring (seção 15.1 do plano). */
class ComandaTest {

    static final Autor AUTOR = new Autor(UUID.randomUUID(), UUID.randomUUID());
    static final Instant AGORA = Instant.parse("2026-09-18T15:00:00Z");
    static final Peso MINIMO = new Peso(20);
    static final ProdutoParaLancamento BUFFET = new ProdutoParaLancamento(
            UUID.randomUUID(), "Buffet por quilo", TipoProduto.POR_QUILO, Dinheiro.de("69.90"), true);
    static final ProdutoParaLancamento SUCO = new ProdutoParaLancamento(
            UUID.randomUUID(), "Suco natural", TipoProduto.UNITARIO, Dinheiro.de("8.50"), true);

    @Test
    void abreComNumeroEStatusAberta() {
        Comanda comanda = Comanda.abrir(42, AUTOR, AGORA);

        assertThat(comanda.getNumero()).isEqualTo(42);
        assertThat(comanda.getStatus()).isEqualTo(StatusComanda.ABERTA);
        assertThat(comanda.subtotal()).isEqualTo(Dinheiro.ZERO);
    }

    @Test
    void numeroForaDaFaixaEhRecusado() {
        assertThatThrownBy(() -> Comanda.abrir(0, AUTOR, AGORA)).satisfies(codigo(CodigoErro.REQUISICAO_INVALIDA));
        assertThatThrownBy(() -> Comanda.abrir(100_000, AUTOR, AGORA))
                .satisfies(codigo(CodigoErro.REQUISICAO_INVALIDA));
    }

    @Test
    void pesagemCalculaOValorComArredondamentoHalfUp() {
        Comanda comanda = Comanda.abrir(1, AUTOR, AGORA);

        ItemComanda item = comanda.lancarPesagem(BUFFET, new Peso(520), MINIMO, AUTOR, AGORA);

        // 69,90 × 520 / 1000 = 36,348 → 36,35
        assertThat(item.getValorTotal()).isEqualTo(Dinheiro.de("36.35"));
        assertThat(item.getTipo()).isEqualTo(TipoItem.PESADO);
        assertThat(item.getDescricao()).isEqualTo("Buffet por quilo");
        assertThat(item.getPrecoKg()).contains(Dinheiro.de("69.90"));
        assertThat(item.getPeso()).contains(new Peso(520));
        assertThat(item.getOperadorId()).isEqualTo(AUTOR.operadorId());
    }

    @Test
    void regraDeValorPesadoEmCasosDeBorda() {
        assertThat(ItemComanda.valorPesado(Dinheiro.de("59.90"), new Peso(1))).isEqualTo(Dinheiro.de("0.06"));
        assertThat(ItemComanda.valorPesado(Dinheiro.de("10.00"), new Peso(5))).isEqualTo(Dinheiro.de("0.05"));
        assertThat(ItemComanda.valorPesado(Dinheiro.de("10.00"), new Peso(4))).isEqualTo(Dinheiro.de("0.04"));
        assertThat(ItemComanda.valorPesado(Dinheiro.de("10.00"), new Peso(15))).isEqualTo(Dinheiro.de("0.15"));
        assertThat(ItemComanda.valorPesado(Dinheiro.de("64.90"), new Peso(1050)))
                .isEqualTo(Dinheiro.de("68.15"));
    }

    @Test
    void itemUnitarioMultiplicaPrecoPelaQuantidade() {
        Comanda comanda = Comanda.abrir(1, AUTOR, AGORA);

        ItemComanda item = comanda.lancarItem(SUCO, 3, AUTOR, AGORA);

        assertThat(item.getValorTotal()).isEqualTo(Dinheiro.de("25.50"));
        assertThat(item.getQuantidade()).contains(3);
    }

    @Test
    void subtotalSomaOsItens() {
        Comanda comanda = Comanda.abrir(1, AUTOR, AGORA);
        comanda.lancarPesagem(BUFFET, new Peso(520), MINIMO, AUTOR, AGORA);
        comanda.lancarItem(SUCO, 1, AUTOR, AGORA);

        assertThat(comanda.subtotal()).isEqualTo(Dinheiro.de("44.85"));
        assertThat(comanda.total()).isEqualTo(Dinheiro.de("44.85"));
    }

    @Test
    void pesagemExigeProdutoPorQuiloAtivo() {
        Comanda comanda = Comanda.abrir(1, AUTOR, AGORA);
        ProdutoParaLancamento inativo =
                new ProdutoParaLancamento(BUFFET.id(), BUFFET.nome(), TipoProduto.POR_QUILO, BUFFET.preco(), false);

        assertThatThrownBy(() -> comanda.lancarPesagem(SUCO, new Peso(520), MINIMO, AUTOR, AGORA))
                .satisfies(codigo(CodigoErro.PRODUTO_INVALIDO));
        assertThatThrownBy(() -> comanda.lancarPesagem(inativo, new Peso(520), MINIMO, AUTOR, AGORA))
                .satisfies(codigo(CodigoErro.PRODUTO_INVALIDO));
    }

    @Test
    void itemUnitarioNaoAceitaProdutoPorQuilo() {
        assertThatThrownBy(() -> Comanda.abrir(1, AUTOR, AGORA).lancarItem(BUFFET, 1, AUTOR, AGORA))
                .satisfies(codigo(CodigoErro.PRODUTO_INVALIDO));
    }

    @Test
    void pesoAbaixoDoMinimoEhRecusado() {
        Comanda comanda = Comanda.abrir(1, AUTOR, AGORA);

        assertThatThrownBy(() -> comanda.lancarPesagem(BUFFET, new Peso(19), MINIMO, AUTOR, AGORA))
                .satisfies(codigo(CodigoErro.PESO_ABAIXO_DO_MINIMO));
        assertThat(comanda.lancarPesagem(BUFFET, new Peso(20), MINIMO, AUTOR, AGORA))
                .isNotNull();
    }

    @Test
    void quantidadeInvalidaEhRecusada() {
        Comanda comanda = Comanda.abrir(1, AUTOR, AGORA);

        assertThatThrownBy(() -> comanda.lancarItem(SUCO, 0, AUTOR, AGORA))
                .satisfies(codigo(CodigoErro.REQUISICAO_INVALIDA));
        assertThatThrownBy(() -> comanda.lancarItem(SUCO, 1000, AUTOR, AGORA))
                .satisfies(codigo(CodigoErro.REQUISICAO_INVALIDA));
    }

    @Test
    void itemGuardaCopiaDoPrecoVigente() {
        Comanda comanda = Comanda.abrir(1, AUTOR, AGORA);
        ItemComanda item = comanda.lancarPesagem(BUFFET, new Peso(1000), MINIMO, AUTOR, AGORA);

        // O produto muda de preço depois; o item já lançado não muda.
        ProdutoParaLancamento reajustado = new ProdutoParaLancamento(
                BUFFET.id(), BUFFET.nome(), TipoProduto.POR_QUILO, Dinheiro.de("79.90"), true);
        comanda.lancarPesagem(reajustado, new Peso(1000), MINIMO, AUTOR, AGORA);

        assertThat(item.getValorTotal()).isEqualTo(Dinheiro.de("69.90"));
        assertThat(comanda.subtotal()).isEqualTo(Dinheiro.de("149.80"));
    }

    @Test
    void dinheiroSempreComDuasCasas() {
        assertThat(Dinheiro.de("8.5").valor().toPlainString()).isEqualTo("8.50");
        assertThat(Dinheiro.de("0.005").valor().toPlainString()).isEqualTo("0.01");
        assertThat(Dinheiro.de("10").vezes(3)).isEqualTo(Dinheiro.de("30.00"));
    }

    static Consumer<Throwable> codigo(CodigoErro esperado) {
        return erro -> assertThat(erro)
                .isInstanceOfSatisfying(
                        ErroNegocioException.class, e -> assertThat(e.codigo()).isEqualTo(esperado));
    }
}
