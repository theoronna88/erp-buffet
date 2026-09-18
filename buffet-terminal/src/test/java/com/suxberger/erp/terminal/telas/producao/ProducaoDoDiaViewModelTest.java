package com.suxberger.erp.terminal.telas.producao;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.producao.DestinoSobra;
import com.suxberger.erp.contrato.producao.LancamentoProducao;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.ProducaoDoDia;
import com.suxberger.erp.contrato.producao.RegistrarProducao;
import com.suxberger.erp.contrato.producao.RegistrarSobra;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.contrato.producao.Sobra;
import com.suxberger.erp.terminal.conexao.ExecucaoResiliente;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProducaoDoDiaViewModelTest {

    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-09-18T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final LocalDate HOJE = LocalDate.of(2026, 9, 18);
    private static final Preparacao ARROZ = new Preparacao(
            UUID.randomUUID(),
            "Arroz branco",
            new BigDecimal("2.500"),
            true,
            List.of(),
            BigDecimal.ZERO,
            BigDecimal.ZERO);
    private static final Preparacao INATIVA = new Preparacao(
            UUID.randomUUID(), "Antiga", BigDecimal.ONE, false, List.of(), BigDecimal.ZERO, BigDecimal.ZERO);

    private final List<Object> enviados = new ArrayList<>();
    private final List<String> pinsPedidos = new ArrayList<>();
    private Optional<String> autorizadorUsado;
    private boolean gerente;

    private final LancamentoProducao lancamento = new LancamentoProducao(
            UUID.randomUUID(),
            HOJE,
            ARROZ.id(),
            "Arroz branco",
            new BigDecimal("5.000"),
            new BigDecimal("12.88"),
            "Cida",
            Instant.now(),
            false,
            null);

    private final ServicoDeProducao servico = new ServicoDeProducao() {
        @Override
        public List<Preparacao> preparacoes() {
            return List.of(ARROZ, INATIVA);
        }

        @Override
        public Preparacao salvarPreparacao(Optional<UUID> id, SalvarPreparacao dados) {
            return ARROZ;
        }

        @Override
        public List<Insumo> insumos() {
            return List.of();
        }

        @Override
        public ProducaoDoDia dia(LocalDate data) {
            enviados.add("dia " + data);
            return new ProducaoDoDia(
                    data,
                    List.of(lancamento),
                    List.of(),
                    List.of(new ProducaoDoDia.PorPreparacao(
                            ARROZ.id(),
                            "Arroz branco",
                            new BigDecimal("5.000"),
                            new BigDecimal("12.88"),
                            BigDecimal.ZERO)));
        }

        @Override
        public LancamentoProducao produzir(RegistrarProducao pedido, UUID chave) {
            enviados.add(pedido);
            return lancamento;
        }

        @Override
        public LancamentoProducao cancelar(UUID id, String motivo, Optional<String> autorizador) {
            enviados.add("cancelar " + motivo);
            autorizadorUsado = autorizador;
            return lancamento;
        }

        @Override
        public Sobra sobra(RegistrarSobra pedido, UUID chave) {
            enviados.add(pedido);
            return new Sobra(
                    UUID.randomUUID(),
                    pedido.data(),
                    ARROZ.id(),
                    "Arroz branco",
                    pedido.cuba(),
                    pedido.kg(),
                    pedido.destino(),
                    "Cida",
                    Instant.now());
        }

        @Override
        public void excluirSobra(UUID sobra) {
            enviados.add("excluir");
        }
    };

    private final ProducaoDoDiaViewModel modelo = new ProducaoDoDiaViewModel(
            servico,
            Tarefas.sincronas(),
            ExecucaoResiliente.DIRETA,
            TratamentoDeErros.soMensagens(),
            UUID::randomUUID,
            p -> gerente && p == Permissao.GERENCIAR_ESTOQUE,
            acao -> {
                pinsPedidos.add(acao);
                return Optional.of("9999");
            },
            RELOGIO);

    @Test
    void carregaODiaESoPreparacoesAtivas() {
        modelo.carregar();

        assertThat(enviados).containsExactly("dia 2026-09-18");
        assertThat(modelo.preparacoes()).containsExactly(ARROZ);
        assertThat(modelo.porPreparacao()).hasSize(1);
    }

    @Test
    void lancaProducaoEmKgNoDiaEscolhido() {
        modelo.dataProperty().set(HOJE.minusDays(1));

        modelo.produzir(ARROZ, "5,5");

        assertThat(enviados.getFirst())
                .isEqualTo(new RegistrarProducao(HOJE.minusDays(1), ARROZ.id(), new BigDecimal("5.500")));
        assertThat(modelo.mensagemProperty().get()).contains("Produção lançada").contains("R$");
    }

    @Test
    void semPreparacaoOuPesoNaoLanca() {
        modelo.produzir(null, "5");
        modelo.produzir(ARROZ, "");
        modelo.produzir(ARROZ, "0");

        assertThat(enviados).isEmpty();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("Informe quantos kg foram produzidos.");
    }

    @Test
    void cozinhaCancelaComPinDaGerenciaEGerenteSemPin() {
        modelo.cancelar(lancamento, "Digitou errado");
        assertThat(pinsPedidos).containsExactly("Cancelar lançamento de produção");
        assertThat(autorizadorUsado).contains("9999");

        gerente = true;
        modelo.cancelar(lancamento, "De novo");
        assertThat(pinsPedidos).hasSize(1);
        assertThat(autorizadorUsado).isEmpty();
    }

    @Test
    void registraSobraPorCuba() {
        modelo.sobra(ARROZ, " Cuba 3 ", "1,2", DestinoSobra.REAPROVEITAMENTO);

        assertThat(enviados.getFirst())
                .isEqualTo(new RegistrarSobra(
                        HOJE, ARROZ.id(), "Cuba 3", new BigDecimal("1.200"), DestinoSobra.REAPROVEITAMENTO));

        modelo.sobra(ARROZ, "", "1", DestinoSobra.DESCARTE);
        assertThat(modelo.mensagemProperty().get()).isEqualTo("Identifique a cuba.");
    }
}
