package com.suxberger.erp.terminal.telas.balanca;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.TipoBalanca;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ItemComanda;
import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.contrato.vendas.TipoItem;
import com.suxberger.erp.hardware.balanca.LeituraPeso;
import com.suxberger.erp.terminal.Fixtures;
import com.suxberger.erp.terminal.conexao.ExecucaoResiliente;
import com.suxberger.erp.terminal.hardware.EstadoDispositivo;
import com.suxberger.erp.terminal.ui.Sinalizador;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class BalancaViewModelTest {

    record Chamada(String tipo, int numero, UUID produto, int valor, UUID chave) {}

    static final Produto BUFFET = new Produto(
            UUID.randomUUID(),
            "Buffet por quilo",
            UUID.randomUUID(),
            TipoProduto.POR_QUILO,
            new BigDecimal("69.90"),
            null,
            true);
    static final Produto SUCO = new Produto(
            UUID.randomUUID(), "Suco", UUID.randomUUID(), TipoProduto.UNITARIO, new BigDecimal("8.50"), null, true);

    private final List<Chamada> chamadas = new ArrayList<>();
    private final Deque<RuntimeException> falhas = new ArrayDeque<>();
    private final List<BalancaViewModel.PesagemLancada> tickets = new ArrayList<>();

    private final ServicoDeComandas servico = new ServicoDeComandas() {
        @Override
        public Optional<Comanda> abertaComNumero(int numero) {
            return Optional.empty();
        }

        @Override
        public Comanda pesar(int numero, UUID produtoId, int gramas, UUID chave) {
            chamadas.add(new Chamada("pesar", numero, produtoId, gramas, chave));
            if (!falhas.isEmpty()) {
                throw falhas.pop();
            }
            return comanda(numero, item(TipoItem.PESADO, gramas));
        }

        @Override
        public Comanda lancarItem(int numero, UUID produtoId, int quantidade, UUID chave) {
            chamadas.add(new Chamada("item", numero, produtoId, quantidade, chave));
            return comanda(numero, item(TipoItem.UNITARIO, 0));
        }

        @Override
        public List<Produto> produtosAtivos() {
            return List.of(BUFFET, SUCO);
        }
    };

    private final BalancaViewModel modelo = new BalancaViewModel(
            servico,
            Tarefas.sincronas(),
            ExecucaoResiliente.DIRETA,
            TratamentoDeErros.soMensagens(),
            Sinalizador.SILENCIOSO,
            UUID::randomUUID,
            (lancada, vm) -> tickets.add(lancada));

    @BeforeEach
    void preparar() {
        modelo.configurar(Optional.of(ConfiguracaoBalanca.simulada()), EstadoDispositivo.pronto("simulada"));
        modelo.carregarProdutos();
    }

    @Test
    void comandaLidaEPratoEstavelLancaAPesagemSozinha() {
        lerComanda("42");

        pesar(0, 520, 520, 520);

        assertThat(chamadas).singleElement().satisfies(c -> {
            assertThat(c.tipo()).isEqualTo("pesar");
            assertThat(c.numero()).isEqualTo(42);
            assertThat(c.produto()).isEqualTo(BUFFET.id());
            assertThat(c.valor()).isEqualTo(520);
        });
        assertThat(modelo.mensagemProperty().get()).contains("Comanda 42").contains("0,520 kg");
        assertThat(modelo.mensagemDeErroProperty().get()).isFalse();
        assertThat(modelo.ultimos()).hasSize(1);
        assertThat(tickets).hasSize(1);
        assertThat(modelo.numeroAtualProperty().get())
                .as("comanda limpa para o próximo prato")
                .isNull();
    }

    @Test
    void mesmoPratoParadoNaBalancaNaoLancaDuasVezes() {
        lerComanda("42");
        pesar(0, 520, 520, 520, 520, 520, 520);
        lerComanda("42");
        pesar(520, 520, 520);

        assertThat(chamadas).hasSize(1);
    }

    @Test
    void retirarZerarEPesarDeNovoLancaOutraPesagem() {
        lerComanda("42");
        pesar(0, 520, 520, 520);
        lerComanda("43");
        pesar(0, 610, 610, 610);

        assertThat(chamadas)
                .extracting(Chamada::numero, Chamada::valor)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(42, 520), org.assertj.core.groups.Tuple.tuple(43, 610));
    }

    @Test
    void pratoAntesDaComandaFicaPendenteELancaQuandoAComandaEhLida() {
        pesar(0, 520, 520, 520);
        assertThat(chamadas).isEmpty();
        assertThat(modelo.mensagemProperty().get()).contains("Leia a comanda");

        lerComanda("7");

        assertThat(chamadas)
                .singleElement()
                .satisfies(c -> assertThat(c.numero()).isEqualTo(7));
    }

    @Test
    void pendenteEhDescartadaSeOPratoForRetirado() {
        pesar(0, 520, 520, 520);
        pesar(0);

        lerComanda("7");

        assertThat(chamadas).isEmpty();
    }

    @Test
    void comConfirmacaoManualSoLancaNoBotao() {
        modelo.configurar(
                Optional.of(new ConfiguracaoBalanca(
                        TipoBalanca.SIMULADA, null, 9600, 20, 3, false, List.of(500), null, 200, 0)),
                EstadoDispositivo.pronto("simulada"));
        lerComanda("5");
        pesar(0, 500, 500, 500);
        assertThat(chamadas).isEmpty();
        assertThat(modelo.pesagemPendenteProperty().get()).isEqualTo(500);

        modelo.confirmarPesagem();

        assertThat(chamadas).hasSize(1);
    }

    @Test
    void conflitoComOutraMaquinaEhRepetidoComAMesmaChave() {
        falhas.push(Fixtures.erro("COMANDA_ALTERADA", 409));
        lerComanda("42");

        pesar(0, 520, 520, 520);

        assertThat(chamadas).hasSize(2);
        assertThat(chamadas.get(0).chave()).isEqualTo(chamadas.get(1).chave());
        assertThat(modelo.ultimos()).hasSize(1);
    }

    @Test
    void erroDeNegocioMostraMensagemEMantemAPesagemPendente() {
        falhas.push(Fixtures.erro("COMANDA_NAO_ABERTA", 422));
        lerComanda("42");

        pesar(0, 520, 520, 520);

        assertThat(modelo.mensagemDeErroProperty().get()).isTrue();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("detalhe COMANDA_NAO_ABERTA");
        assertThat(modelo.pesagemPendenteProperty().get()).isEqualTo(520);
        assertThat(modelo.ultimos()).isEmpty();

        lerComanda("43");
        assertThat(chamadas).extracting(Chamada::numero).containsExactly(42, 43);
    }

    @Test
    void itemUnitarioExigeComandaEAMantemParaOutrosItens() {
        modelo.lancarItem(SUCO);
        assertThat(chamadas).isEmpty();
        assertThat(modelo.mensagemDeErroProperty().get()).isTrue();

        lerComanda("42");
        modelo.lancarItem(SUCO);
        modelo.lancarItem(SUCO);

        assertThat(chamadas).extracting(Chamada::tipo).containsExactly("item", "item");
        assertThat(modelo.numeroAtualProperty().get()).isEqualTo(42);
    }

    @Test
    void numeroInvalidoEhRecusado() {
        lerComanda("abc");

        assertThat(modelo.mensagemDeErroProperty().get()).isTrue();
        assertThat(modelo.numeroAtualProperty().get()).isNull();
    }

    @Test
    void mostradorAcompanhaAsLeituras() {
        modelo.receberLeitura(new LeituraPeso.Estavel(1050));
        assertThat(modelo.pesoExibidoProperty().get()).isEqualTo("1,050 kg");
        assertThat(modelo.situacaoPesoProperty().get()).isEqualTo("Estável");

        modelo.receberLeitura(new LeituraPeso.SemResposta());
        assertThat(modelo.situacaoPesoProperty().get()).isEqualTo("Sem resposta da balança");
    }

    @Test
    void semBalancaAvisaMasDeixaLancarItens() {
        modelo.configurar(Optional.empty(), EstadoDispositivo.naoConfigurado());

        assertThat(modelo.balancaDisponivelProperty().get()).isFalse();
        assertThat(modelo.avisoBalancaProperty().get()).contains("Itens unitários continuam disponíveis");
        lerComanda("42");
        modelo.lancarItem(SUCO);
        assertThat(chamadas).hasSize(1);
    }

    @Test
    void produtoPorQuiloEhPreSelecionado() {
        assertThat(modelo.produtoPorQuiloProperty().get()).isEqualTo(BUFFET);
        assertThat(modelo.produtosUnitarios()).containsExactly(SUCO);
    }

    private void lerComanda(String numero) {
        modelo.numeroDigitadoProperty().set(numero);
        modelo.confirmarComanda();
    }

    private void pesar(int... gramas) {
        for (int g : gramas) {
            modelo.receberLeitura(new LeituraPeso.Estavel(g));
        }
    }

    public static Comanda comanda(int numero, ItemComanda item) {
        return new Comanda(
                UUID.randomUUID(),
                numero,
                StatusComanda.ABERTA,
                Instant.now(),
                null,
                List.of(item),
                List.of(),
                item.valorTotal(),
                BigDecimal.ZERO,
                item.valorTotal(),
                BigDecimal.ZERO,
                item.valorTotal(),
                BigDecimal.ZERO,
                null,
                null,
                1);
    }

    public static ItemComanda item(TipoItem tipo, int gramas) {
        BigDecimal valor = tipo == TipoItem.PESADO
                ? new BigDecimal("69.90")
                        .multiply(BigDecimal.valueOf(gramas))
                        .divide(BigDecimal.valueOf(1000), 2, RoundingMode.HALF_UP)
                : new BigDecimal("8.50");
        return new ItemComanda(
                UUID.randomUUID(),
                tipo,
                BUFFET.id(),
                "Buffet por quilo",
                tipo == TipoItem.PESADO ? gramas : null,
                new BigDecimal("69.90"),
                null,
                null,
                valor,
                Instant.now(),
                UUID.randomUUID(),
                false,
                null);
    }
}
