package com.suxberger.erp.terminal.telas.producao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.estoque.Unidade;
import com.suxberger.erp.contrato.producao.ItemFicha;
import com.suxberger.erp.contrato.producao.LancamentoProducao;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.ProducaoDoDia;
import com.suxberger.erp.contrato.producao.RegistrarProducao;
import com.suxberger.erp.contrato.producao.RegistrarSobra;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.contrato.producao.Sobra;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FichasViewModelTest {

    static final Insumo ARROZ = insumo("Arroz", Unidade.KG, "6.0000", true);
    static final Insumo OLEO = insumo("Óleo", Unidade.L, "8.0000", true);
    static final Insumo VELHO = insumo("Tempero antigo", Unidade.KG, "1.0000", false);

    private final List<SalvarPreparacao> salvas = new ArrayList<>();
    private final Preparacao arrozBranco = new Preparacao(
            UUID.randomUUID(),
            "Arroz branco",
            new BigDecimal("2.500"),
            true,
            List.of(new ItemFicha(
                    ARROZ.id(),
                    "Arroz",
                    Unidade.KG,
                    new BigDecimal("1.000"),
                    ARROZ.custoMedio(),
                    new BigDecimal("6.00"))),
            new BigDecimal("6.00"),
            new BigDecimal("2.4000"));

    private final ServicoDeProducao servico = new ServicoDeProducao() {
        @Override
        public List<Preparacao> preparacoes() {
            return List.of(arrozBranco);
        }

        @Override
        public Preparacao salvarPreparacao(Optional<UUID> id, SalvarPreparacao dados) {
            salvas.add(dados);
            return arrozBranco;
        }

        @Override
        public List<Insumo> insumos() {
            return List.of(ARROZ, OLEO, VELHO);
        }

        @Override
        public ProducaoDoDia dia(LocalDate data) {
            throw new UnsupportedOperationException();
        }

        @Override
        public LancamentoProducao produzir(RegistrarProducao pedido, UUID chave) {
            throw new UnsupportedOperationException();
        }

        @Override
        public LancamentoProducao cancelar(UUID lancamento, String motivo, Optional<String> autorizador) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Sobra sobra(RegistrarSobra pedido, UUID chave) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void excluirSobra(UUID sobra) {
            throw new UnsupportedOperationException();
        }
    };

    private final FichasViewModel modelo =
            new FichasViewModel(servico, Tarefas.sincronas(), TratamentoDeErros.soMensagens(), true);

    @Test
    void carregaSoInsumosAtivosParaAFicha() {
        modelo.carregar();

        assertThat(modelo.preparacoes()).containsExactly(arrozBranco);
        assertThat(modelo.insumos()).containsExactly(ARROZ, OLEO);
    }

    @Test
    void formularioSomaInsumoRepetidoEEstimaOCusto() {
        FormularioDeFicha formulario = new FormularioDeFicha();
        formulario.nome.set("Arroz branco");
        formulario.rendimentoKg.set("2,5");
        formulario.adicionar(ARROZ, "0,6");
        formulario.adicionar(ARROZ, "0,4");
        formulario.adicionar(OLEO, "0,05");

        assertThat(formulario.linhas).hasSize(2);
        // (1 × 6 + 0,05 × 8) ÷ 2,5 = 2,56
        assertThat(formulario.custoPorKg()).contains(new BigDecimal("2.5600"));

        modelo.salvar(formulario);
        assertThat(salvas.getFirst().itens())
                .containsExactly(
                        new SalvarPreparacao.Item(ARROZ.id(), new BigDecimal("1.000")),
                        new SalvarPreparacao.Item(OLEO.id(), new BigDecimal("0.050")));
        assertThat(salvas.getFirst().rendimentoKg()).isEqualByComparingTo("2.5");
    }

    @Test
    void formularioIncompletoNaoVaiAoServidor() {
        FormularioDeFicha formulario = new FormularioDeFicha();
        formulario.nome.set("Sem insumos");
        formulario.rendimentoKg.set("1");

        modelo.salvar(formulario);

        assertThat(salvas).isEmpty();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("Acrescente ao menos um insumo à ficha.");
        assertThat(formulario.custoPorKg()).contains(new BigDecimal("0.0000"));
        formulario.rendimentoKg.set("x");
        assertThat(formulario.custoPorKg()).isEmpty();
        assertThatThrownBy(() -> formulario.adicionar(ARROZ, "0")).hasMessageContaining("maior que zero");
    }

    @Test
    void edicaoCarregaAFicha() {
        FormularioDeFicha formulario = new FormularioDeFicha();

        formulario.carregar(arrozBranco, List.of(ARROZ, OLEO));

        assertThat(formulario.id()).contains(arrozBranco.id());
        assertThat(formulario.rendimentoKg.get()).isEqualTo("2,500");
        assertThat(formulario.linhas)
                .extracting(FormularioDeFicha.Linha::insumo)
                .containsExactly(ARROZ);
    }

    static Insumo insumo(String nome, Unidade unidade, String custo, boolean ativo) {
        return new Insumo(
                UUID.randomUUID(),
                nome,
                unidade,
                BigDecimal.ZERO,
                new BigDecimal("10.000"),
                new BigDecimal(custo),
                ativo);
    }
}
