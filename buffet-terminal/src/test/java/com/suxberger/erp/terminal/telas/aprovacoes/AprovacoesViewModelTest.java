package com.suxberger.erp.terminal.telas.aprovacoes;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.financeiro.AprovarFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.FechamentoAguardando;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.contrato.financeiro.StatusSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ValorPorForma;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AprovacoesViewModelTest {

    private final List<FechamentoAguardando> pendentes = new ArrayList<>(List.of(pendente("Caixa 1", "Carlos")));
    private final List<AprovarFechamentoCaixa> decisoes = new ArrayList<>();

    private final ServicoDeAprovacoes servico = new ServicoDeAprovacoes() {
        @Override
        public List<FechamentoAguardando> aguardando() {
            return List.copyOf(pendentes);
        }

        @Override
        public ConferenciaCaixa decidir(UUID sessao, AprovarFechamentoCaixa decisao) {
            decisoes.add(decisao);
            pendentes.removeIf(p -> p.sessao().id().equals(sessao));
            return pendentes.isEmpty() ? null : pendentes.getFirst().sessao().conferencia();
        }
    };

    private final AprovacoesViewModel modelo =
            new AprovacoesViewModel(servico, Tarefas.sincronas(), TratamentoDeErros.soMensagens());

    @Test
    void aprovaComJustificativaEAtualizaALista() {
        modelo.carregar();
        modelo.selecionadoProperty().set(modelo.aguardando().getFirst());

        modelo.aprovar(" ");
        assertThat(decisoes).isEmpty();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("Escreva a justificativa da aprovação.");

        modelo.aprovar(" Conferido com o operador ");

        assertThat(decisoes)
                .containsExactly(new AprovarFechamentoCaixa(
                        DecisaoFechamentoCaixa.APROVADO, "Conferido com o operador", List.of()));
        assertThat(modelo.aguardando()).isEmpty();
        assertThat(modelo.selecionadoProperty().get()).isNull();
        assertThat(modelo.mensagemProperty().get())
                .contains("aprovado")
                .contains("Caixa 1")
                .contains("Carlos");
    }

    @Test
    void corrigeComAContagemCerta() {
        modelo.carregar();
        modelo.selecionadoProperty().set(modelo.aguardando().getFirst());
        Map<FormaPagamento, String> contagem = new EnumMap<>(FormaPagamento.class);
        contagem.put(FormaPagamento.DINHEIRO, "100,00");
        contagem.put(FormaPagamento.CREDITO, "");

        modelo.corrigir("R$ 40 eram do cartão", contagem);

        assertThat(decisoes.getFirst().decisao()).isEqualTo(DecisaoFechamentoCaixa.CORRIGIDO);
        assertThat(decisoes.getFirst().contadoCorrigido())
                .containsExactly(
                        new ValorPorForma(FormaPagamento.DINHEIRO, new BigDecimal("100.00")),
                        new ValorPorForma(FormaPagamento.CREDITO, new BigDecimal("0.00")));
    }

    @Test
    void semFechamentoEscolhidoNaoDecide() {
        modelo.carregar();

        modelo.aprovar("Ok");

        assertThat(decisoes).isEmpty();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("Escolha um fechamento na lista.");
    }

    @Test
    void recarregarMantemOEscolhidoSeAindaEstiverPendente() {
        modelo.carregar();
        FechamentoAguardando escolhido = modelo.aguardando().getFirst();
        modelo.selecionadoProperty().set(escolhido);
        pendentes.add(pendente("Caixa 2", "Dora"));

        modelo.carregar();

        assertThat(modelo.aguardando()).hasSize(2);
        assertThat(modelo.selecionadoProperty().get()).isEqualTo(escolhido);
    }

    private static FechamentoAguardando pendente(String terminal, String operador) {
        UUID id = UUID.randomUUID();
        ConferenciaCaixa conferencia = new ConferenciaCaixa(
                id,
                StatusSessaoCaixa.AGUARDANDO_APROVACAO,
                Instant.now(),
                Instant.now(),
                new BigDecimal("100.00"),
                3,
                List.of(new ConferenciaCaixa.Linha(
                        FormaPagamento.DINHEIRO,
                        new BigDecimal("100.00"),
                        new BigDecimal("140.00"),
                        new BigDecimal("40.00"),
                        new BigDecimal("140.00"))),
                true,
                new BigDecimal("40.00"),
                "Troco dado a mais",
                null,
                null);
        SessaoCaixa sessao = new SessaoCaixa(
                id,
                UUID.randomUUID(),
                UUID.randomUUID(),
                StatusSessaoCaixa.AGUARDANDO_APROVACAO,
                Instant.now(),
                Instant.now(),
                new BigDecimal("100.00"),
                3,
                new BigDecimal("40.00"),
                List.of(),
                conferencia);
        return new FechamentoAguardando(sessao, terminal, operador);
    }
}
