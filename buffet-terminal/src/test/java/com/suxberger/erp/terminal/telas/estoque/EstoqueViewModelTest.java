package com.suxberger.erp.terminal.telas.estoque;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.estoque.MovimentoEstoque;
import com.suxberger.erp.contrato.estoque.RegistrarEntrada;
import com.suxberger.erp.contrato.estoque.RegistrarInventario;
import com.suxberger.erp.contrato.estoque.SalvarInsumo;
import com.suxberger.erp.contrato.estoque.Unidade;
import com.suxberger.erp.terminal.conexao.ExecucaoResiliente;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EstoqueViewModelTest {

    private Insumo arroz = new Insumo(
            UUID.randomUUID(),
            "Arroz",
            Unidade.KG,
            new BigDecimal("5.000"),
            new BigDecimal("10.000"),
            new BigDecimal("5.0000"),
            true);
    private final List<Object> enviados = new ArrayList<>();
    private final List<UUID> chaves = new ArrayList<>();

    private final ServicoDeEstoque servico = new ServicoDeEstoque() {
        @Override
        public List<Insumo> insumos() {
            return List.of(arroz);
        }

        @Override
        public Insumo salvarInsumo(Optional<UUID> id, SalvarInsumo dados) {
            enviados.add(dados);
            return arroz;
        }

        @Override
        public Insumo entrada(RegistrarEntrada entrada, UUID chave) {
            enviados.add(entrada);
            chaves.add(chave);
            arroz = new Insumo(
                    arroz.id(),
                    "Arroz",
                    Unidade.KG,
                    arroz.estoqueMinimo(),
                    new BigDecimal("15.000"),
                    new BigDecimal("6.0000"),
                    true);
            return arroz;
        }

        @Override
        public Insumo inventario(RegistrarInventario contagem, UUID chave) {
            enviados.add(contagem);
            arroz = new Insumo(
                    arroz.id(),
                    "Arroz",
                    Unidade.KG,
                    arroz.estoqueMinimo(),
                    contagem.contado(),
                    arroz.custoMedio(),
                    true);
            return arroz;
        }

        @Override
        public List<MovimentoEstoque> movimentos(UUID insumo) {
            return List.of();
        }
    };

    private final EstoqueViewModel modelo = new EstoqueViewModel(
            servico, Tarefas.sincronas(), ExecucaoResiliente.DIRETA, TratamentoDeErros.soMensagens(), UUID::randomUUID);

    @Test
    void carregaESomaOValorEmEstoque() {
        modelo.carregar();

        assertThat(modelo.insumos()).containsExactly(arroz);
        assertThat(modelo.valorEmEstoque().get()).isEqualByComparingTo("50.00");
    }

    @Test
    void entradaComValoresEmFormatoBrasileiro() {
        modelo.entrada(arroz, "5", "40,00", " Atacadão ", "");

        assertThat(enviados)
                .containsExactly(new RegistrarEntrada(
                        arroz.id(), new BigDecimal("5.000"), new BigDecimal("40.00"), "Atacadão", null));
        assertThat(chaves).hasSize(1);
        assertThat(modelo.mensagemProperty().get()).contains("Custo médio: R$ 6,0000/kg");
    }

    @Test
    void entradaInvalidaNaoVaiAoServidor() {
        modelo.entrada(arroz, "0", "10,00", null, null);
        assertThat(modelo.mensagemProperty().get()).contains("maior que zero");

        modelo.entrada(arroz, "abc", "10,00", null, null);
        assertThat(modelo.mensagemProperty().get()).startsWith("Quantidade inválida");

        assertThat(enviados).isEmpty();
    }

    @Test
    void inventarioMostraOAjuste() {
        Insumo antes = arroz;

        modelo.inventario(antes, "9,25", "quebra");

        assertThat(enviados).containsExactly(new RegistrarInventario(antes.id(), new BigDecimal("9.250"), "quebra"));
        assertThat(modelo.mensagemProperty().get()).contains("ajuste de -0,750 kg");
    }

    @Test
    void cadastroExigeNomeEAceitaMinimoVazio() {
        modelo.salvarInsumo(Optional.empty(), " ", Unidade.KG, "", true);
        assertThat(enviados).isEmpty();

        modelo.salvarInsumo(Optional.empty(), " Feijão ", Unidade.KG, "", true);
        assertThat(enviados).containsExactly(new SalvarInsumo("Feijão", Unidade.KG, new BigDecimal("0.000"), true));
    }
}
