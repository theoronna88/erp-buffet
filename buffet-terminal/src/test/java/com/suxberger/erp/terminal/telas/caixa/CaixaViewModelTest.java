package com.suxberger.erp.terminal.telas.caixa;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.contrato.financeiro.StatusSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ValorPorForma;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ComandaResumo;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.ItemComanda;
import com.suxberger.erp.contrato.vendas.Pagamento;
import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal;
import com.suxberger.erp.contrato.vendas.TipoItem;
import com.suxberger.erp.terminal.Fixtures;
import com.suxberger.erp.terminal.conexao.ExecucaoResiliente;
import com.suxberger.erp.terminal.sessao.SessaoOperador;
import com.suxberger.erp.terminal.ui.Sinalizador;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CaixaViewModelTest {

    /** Serviço falso com uma comanda de R$ 44,85 (pesagem 36,35 + suco 8,50) e cálculo de pagamentos. */
    class ServicoFalso implements ServicoDeCaixa {
        SessaoCaixa sessao;
        Comanda comanda = comanda(List.of(), BigDecimal.ZERO, StatusComanda.ABERTA);
        final List<String> chamadas = new ArrayList<>();
        final List<UUID> chaves = new ArrayList<>();
        final Deque<RuntimeException> falhas = new ArrayDeque<>();
        Optional<String> ultimoAutorizador = Optional.empty();

        @Override
        public Optional<SessaoCaixa> sessaoAtual() {
            return Optional.ofNullable(sessao);
        }

        @Override
        public SessaoCaixa abrirCaixa(BigDecimal fundoTroco) {
            chamadas.add("abrir " + fundoTroco);
            sessao = sessao(fundoTroco);
            return sessao;
        }

        @Override
        public SessaoCaixa sangria(UUID s, BigDecimal valor, String motivo, Optional<String> autorizador, UUID chave) {
            chamadas.add("sangria " + valor);
            ultimoAutorizador = autorizador;
            return sessao;
        }

        @Override
        public SessaoCaixa suprimento(UUID s, BigDecimal valor, String motivo, UUID chave) {
            chamadas.add("suprimento " + valor);
            return sessao;
        }

        /** Esperado: R$ 100,00 em dinheiro. Qualquer outro valor contado não bate. */
        ConferenciaCaixa conferencia(
                UUID s, List<ValorPorForma> contado, StatusSessaoCaixa status, String justificativa) {
            BigDecimal emDinheiro = contado.stream()
                    .filter(v -> v.forma() == FormaPagamento.DINHEIRO)
                    .map(ValorPorForma::valor)
                    .findFirst()
                    .orElse(BigDecimal.ZERO);
            BigDecimal diferenca = emDinheiro.subtract(new BigDecimal("100.00"));
            return new ConferenciaCaixa(
                    s,
                    status,
                    Instant.now(),
                    Instant.now(),
                    new BigDecimal("100.00"),
                    1,
                    List.of(new ConferenciaCaixa.Linha(
                            FormaPagamento.DINHEIRO, new BigDecimal("100.00"), emDinheiro, diferenca, emDinheiro)),
                    diferenca.signum() != 0,
                    diferenca,
                    justificativa,
                    null,
                    null);
        }

        @Override
        public ConferenciaCaixa conferirCaixa(UUID s, List<ValorPorForma> contado) {
            chamadas.add("conferir caixa");
            return conferencia(s, contado, StatusSessaoCaixa.ABERTA, null);
        }

        @Override
        public ConferenciaCaixa fecharCaixa(
                UUID s, List<ValorPorForma> contado, Optional<String> justificativa, UUID chave) {
            chamadas.add("fechar caixa " + contado + " " + justificativa.orElse("-"));
            ConferenciaCaixa conferencia =
                    conferencia(s, contado, StatusSessaoCaixa.ABERTA, justificativa.orElse(null));
            StatusSessaoCaixa status =
                    conferencia.divergente() ? StatusSessaoCaixa.AGUARDANDO_APROVACAO : StatusSessaoCaixa.FECHADA;
            sessao = status == StatusSessaoCaixa.FECHADA ? null : pendente(sessao, conferencia);
            return conferencia(s, contado, status, justificativa.orElse(null));
        }

        @Override
        public ConferenciaCaixa conferencia(UUID s) {
            chamadas.add("conferencia");
            return conferencia(s, List.of(), StatusSessaoCaixa.FECHADA, "-");
        }

        @Override
        public ConferenciaCaixa aprovarFechamento(
                UUID s,
                DecisaoFechamentoCaixa decisao,
                String parecer,
                List<ValorPorForma> contadoCorrigido,
                Optional<String> autorizador) {
            chamadas.add("decidir " + decisao + " " + parecer + " " + contadoCorrigido);
            ultimoAutorizador = autorizador;
            sessao = null;
            return conferencia(s, contadoCorrigido, StatusSessaoCaixa.FECHADA, "-");
        }

        @Override
        public List<ComandaResumo> abertas() {
            return comanda.status() == StatusComanda.ABERTA
                    ? List.of(new ComandaResumo(comanda.id(), 42, Instant.now(), 2, comanda.total()))
                    : List.of();
        }

        @Override
        public Optional<Comanda> abertaComNumero(int numero) {
            return numero == 42 && comanda.status() == StatusComanda.ABERTA ? Optional.of(comanda) : Optional.empty();
        }

        @Override
        public Comanda lancarItem(int numero, UUID produto, int quantidade, UUID chave) {
            chamadas.add("item");
            return comanda;
        }

        @Override
        public Comanda pagar(UUID id, FormaPagamento forma, BigDecimal valor, UUID chave) {
            chamadas.add("pagar " + forma + " " + valor);
            chaves.add(chave);
            if (!falhas.isEmpty()) {
                throw falhas.pop();
            }
            List<Pagamento> pagamentos = new ArrayList<>(comanda.pagamentos());
            BigDecimal restante = comanda.restante();
            BigDecimal aplicado = valor.min(restante);
            pagamentos.add(new Pagamento(
                    UUID.randomUUID(),
                    forma,
                    aplicado,
                    forma == FormaPagamento.DINHEIRO ? valor : null,
                    forma == FormaPagamento.DINHEIRO ? valor.subtract(aplicado) : BigDecimal.ZERO,
                    Instant.now()));
            comanda = comanda(pagamentos, BigDecimal.ZERO, StatusComanda.ABERTA);
            return comanda;
        }

        @Override
        public Comanda removerPagamento(UUID id, UUID pagamento) {
            return comanda;
        }

        @Override
        public Comanda desconto(UUID id, BigDecimal valor, String motivo, Optional<String> autorizador) {
            chamadas.add("desconto " + valor);
            ultimoAutorizador = autorizador;
            return comanda;
        }

        @Override
        public Comanda cancelarItem(UUID id, UUID item, String motivo, Optional<String> autorizador) {
            chamadas.add("cancelar item " + motivo);
            ultimoAutorizador = autorizador;
            return comanda;
        }

        @Override
        public Comanda cancelarComanda(UUID id, String motivo, Optional<String> autorizador) {
            chamadas.add("cancelar comanda");
            comanda = comanda(comanda.pagamentos(), BigDecimal.ZERO, StatusComanda.CANCELADA);
            return comanda;
        }

        @Override
        public List<ComandaResumo> fechadasNestaSessao() {
            chamadas.add("fechadas");
            return comanda.status() == StatusComanda.FECHADA
                    ? List.of(new ComandaResumo(comanda.id(), 42, Instant.now(), 2, comanda.total()))
                    : List.of();
        }

        @Override
        public Comanda reabrir(UUID id, String motivo, Optional<String> autorizador, UUID chave) {
            chamadas.add("reabrir " + motivo);
            chaves.add(chave);
            ultimoAutorizador = autorizador;
            comanda = comanda(comanda.pagamentos(), BigDecimal.ZERO, StatusComanda.ABERTA);
            return comanda;
        }

        @Override
        public Comanda fechar(UUID id, Optional<String> documento, TipoDocumentoFiscal tipo, UUID chave) {
            chamadas.add("fechar " + documento.orElse("-") + " " + tipo);
            comanda = comanda(comanda.pagamentos(), BigDecimal.ZERO, StatusComanda.FECHADA);
            return comanda;
        }

        @Override
        public List<Produto> produtosAtivos() {
            return List.of();
        }
    }

    class SaidaFalsa implements SaidaDoCaixa {
        final List<String> saidas = new ArrayList<>();
        boolean impressoraComDefeito;

        @Override
        public boolean comprovante(Comanda comanda, String operador) {
            if (impressoraComDefeito) {
                throw new IllegalStateException("sem papel");
            }
            saidas.add("comprovante " + comanda.numero() + " " + operador);
            return true;
        }

        @Override
        public boolean conferencia(Comanda comanda) {
            saidas.add("conferencia");
            return true;
        }

        @Override
        public boolean abrirGaveta() {
            saidas.add("gaveta");
            return true;
        }

        @Override
        public boolean relatorioDeCaixa(ConferenciaCaixa conferencia, String operador) {
            saidas.add("relatorio " + operador);
            return true;
        }
    }

    static final UUID COMANDA = UUID.randomUUID();

    private final ServicoFalso servico = new ServicoFalso();
    private final SaidaFalsa saida = new SaidaFalsa();
    private final SessaoOperador sessao = new SessaoOperador();
    private final List<String> pinsPedidos = new ArrayList<>();
    private Optional<String> pinDigitado = Optional.of("9999");
    private CaixaViewModel modelo;

    @BeforeEach
    void preparar() {
        sessao.iniciar(Fixtures.sessao("Carla", Permissao.OPERAR_CAIXA, Permissao.FECHAR_COMANDA));
        modelo = new CaixaViewModel(
                servico,
                Tarefas.sincronas(),
                ExecucaoResiliente.DIRETA,
                TratamentoDeErros.soMensagens(),
                Sinalizador.SILENCIOSO,
                UUID::randomUUID,
                sessao,
                saida,
                acao -> {
                    pinsPedidos.add(acao);
                    return pinDigitado;
                });
        // Por padrão o caixa já está aberto; os testes de abertura começam com ele fechado.
        servico.sessao = sessao(new BigDecimal("100.00"));
        modelo.carregar();
    }

    private void comCaixaFechado() {
        servico.sessao = null;
        modelo.carregar();
    }

    @Test
    void semSessaoOCaixaAbreComOFundoInformado() {
        comCaixaFechado();
        assertThat(modelo.sessaoCaixaProperty().get()).isNull();

        assertThat(modelo.confirmacaoDeAbertura("100,00"))
                .contains("Confirma a abertura do caixa com fundo de troco de R$ 100,00?");
        modelo.abrirCaixa("100,00");

        assertThat(servico.chamadas).containsExactly("abrir 100.00");
        assertThat(modelo.sessaoCaixaProperty().get()).isNotNull();
    }

    @Test
    void lerComandaMostraOTotalEPropoeORestanteComoValor() {
        lerComanda42();

        assertThat(modelo.comandaProperty().get().total()).isEqualByComparingTo("44.85");
        assertThat(modelo.valorPagamentoProperty().get()).isEqualTo("44,85");
    }

    @Test
    void comandaQueNaoEstaAbertaAvisa() {
        modelo.numeroDigitadoProperty().set("7");
        modelo.lerComanda();

        assertThat(modelo.comandaProperty().get()).isNull();
        assertThat(modelo.mensagemDeErroProperty().get()).isTrue();
    }

    @Test
    void pagamentoMistoFechaImprimeComprovanteEAbreAGaveta() {
        servico.sessao = sessao(BigDecimal.ZERO);
        modelo.carregar();
        lerComanda42();

        modelo.valorPagamentoProperty().set("20,00");
        modelo.pagar(FormaPagamento.PIX);
        assertThat(modelo.valorPagamentoProperty().get()).isEqualTo("24,85");
        modelo.valorPagamentoProperty().set("50");
        modelo.pagar(FormaPagamento.DINHEIRO);
        modelo.fechar();

        assertThat(servico.chamadas).containsSubsequence("pagar PIX 20.00", "pagar DINHEIRO 50.00", "fechar - CUPOM");
        assertThat(saida.saidas).containsExactly("comprovante 42 Carla", "gaveta");
        assertThat(modelo.comandaProperty().get()).isNull();
        assertThat(modelo.mensagemProperty().get())
                .contains("Comanda 42 fechada")
                .contains("Troco: R$ 25,15");
    }

    @Test
    void semDinheiroNaoAbreGaveta() {
        servico.sessao = sessao(BigDecimal.ZERO);
        modelo.carregar();
        lerComanda42();
        modelo.pagar(FormaPagamento.DEBITO);

        modelo.fechar();

        assertThat(saida.saidas).containsExactly("comprovante 42 Carla");
    }

    @Test
    void cpfNaNotaENotaGrandeVaoNoFechamento() {
        servico.sessao = sessao(BigDecimal.ZERO);
        modelo.carregar();
        lerComanda42();
        modelo.pagar(FormaPagamento.PIX);
        modelo.documentoProperty().set("529.982.247-25");
        modelo.notaGrandeProperty().set(true);

        modelo.fechar();

        assertThat(servico.chamadas).contains("fechar 529.982.247-25 NOTA_GRANDE");
    }

    @Test
    void fundoDeTrocoEhObrigatorioParaAbrir() {
        comCaixaFechado();

        assertThat(modelo.confirmacaoDeAbertura(" ")).isEmpty();
        modelo.abrirCaixa("");

        assertThat(servico.chamadas).isEmpty();
        assertThat(modelo.mensagemProperty().get()).contains("fundo de troco");
    }

    @Test
    void comOCaixaFechadoNenhumaOperacaoEhLiberada() {
        comCaixaFechado();

        lerComanda42();
        modelo.selecionar(new ComandaResumo(COMANDA, 42, Instant.now(), 2, new BigDecimal("44.85")));
        modelo.pagar(FormaPagamento.PIX);
        modelo.fechar();
        modelo.imprimirConferencia();

        assertThat(modelo.comandaProperty().get()).isNull();
        assertThat(servico.chamadas).isEmpty();
        assertThat(saida.saidas).isEmpty();
        assertThat(modelo.mensagemProperty().get())
                .isEqualTo("Abra o caixa e confirme o fundo de troco antes de operar.");
    }

    @Test
    void naoFechaComValorFaltando() {
        lerComanda42();
        modelo.fechar();
        assertThat(modelo.mensagemProperty().get()).contains("Falta pagar R$ 44,85");
        assertThat(servico.chamadas).noneMatch(c -> c.startsWith("fechar"));
    }

    @Test
    void falhaNaImpressoraNaoDesfazOFechamento() {
        servico.sessao = sessao(BigDecimal.ZERO);
        saida.impressoraComDefeito = true;
        modelo.carregar();
        lerComanda42();
        modelo.pagar(FormaPagamento.PIX);

        modelo.fechar();

        assertThat(servico.comanda.status()).isEqualTo(StatusComanda.FECHADA);
        assertThat(modelo.mensagemProperty().get()).contains("fechada").contains("sem papel");
    }

    @Test
    void cancelarItemSemPermissaoPedePinDoGerente() {
        lerComanda42();
        ItemComanda item = modelo.comandaProperty().get().itens().getFirst();

        modelo.cancelarItem(item, "Pesado errado");

        assertThat(pinsPedidos).containsExactly("Cancelar item");
        assertThat(servico.ultimoAutorizador).contains("9999");
        assertThat(servico.chamadas).contains("cancelar item Pesado errado");
    }

    @Test
    void gerenteQueCancelaODialogoNaoCancelaNada() {
        pinDigitado = Optional.empty();
        lerComanda42();

        modelo.cancelarItem(modelo.comandaProperty().get().itens().getFirst(), "x");

        assertThat(servico.chamadas).noneMatch(c -> c.startsWith("cancelar"));
    }

    @Test
    void quemTemAPermissaoNaoPrecisaDePin() {
        sessao.iniciar(Fixtures.sessao("Gabi", Permissao.OPERAR_CAIXA, Permissao.DAR_DESCONTO));
        lerComanda42();

        modelo.aplicarDesconto("4,85", "Fidelidade");

        assertThat(pinsPedidos).isEmpty();
        assertThat(servico.ultimoAutorizador).isEmpty();
        assertThat(servico.chamadas).contains("desconto 4.85");
    }

    @Test
    void conflitoNoPagamentoEhRepetidoComAMesmaChave() {
        servico.falhas.push(Fixtures.erro("COMANDA_ALTERADA", 409));
        lerComanda42();

        modelo.pagar(FormaPagamento.PIX);

        assertThat(servico.chaves).hasSize(2);
        assertThat(servico.chaves.get(0)).isEqualTo(servico.chaves.get(1));
        assertThat(modelo.comandaProperty().get().restante()).isEqualByComparingTo("0");
    }

    @Test
    void comandaFechadaEmOutroTerminalSaiDaTela() {
        lerComanda42();
        servico.comanda = comanda(List.of(), BigDecimal.ZERO, StatusComanda.FECHADA);

        modelo.comandaMudou(COMANDA);

        assertThat(modelo.comandaProperty().get()).isNull();
        assertThat(modelo.mensagemProperty().get()).contains("outro terminal");
        assertThat(modelo.abertas()).isEmpty();
    }

    @Test
    void caixaQueBateFechaDiretoEImprimeORelatorio() {
        modelo.fecharCaixa(contagem("100,00"));

        assertThat(servico.chamadas).first().isEqualTo("conferir caixa");
        assertThat(servico.chamadas)
                .last()
                .asString()
                .startsWith("fechar caixa")
                .endsWith(" -");
        assertThat(saida.saidas).containsExactly("relatorio Carla");
        assertThat(modelo.sessaoCaixaProperty().get()).isNull();
        assertThat(modelo.divergenciaProperty().get()).isNull();
    }

    @Test
    void caixaQueNaoBateMostraADivergenciaEExigeJustificativa() {
        modelo.fecharCaixa(contagem("140,00"));

        assertThat(servico.chamadas).containsExactly("conferir caixa");
        assertThat(modelo.divergenciaProperty().get()).isNotNull();
        assertThat(modelo.mensagemProperty().get()).contains("não bateu em Dinheiro");

        modelo.fecharComJustificativa("  ");
        assertThat(servico.chamadas).containsExactly("conferir caixa");

        modelo.fecharComJustificativa("Troco dado a mais");
        assertThat(servico.chamadas).last().asString().contains("Troco dado a mais");
        assertThat(modelo.sessaoCaixaProperty().get().status()).isEqualTo(StatusSessaoCaixa.AGUARDANDO_APROVACAO);
        assertThat(saida.saidas).as("relatório só depois da decisão do gerente").isEmpty();
    }

    @Test
    void aguardandoAprovacaoNadaEhLiberado() {
        modelo.fecharCaixa(contagem("140,00"));
        modelo.fecharComJustificativa("Troco dado a mais");
        servico.chamadas.clear();

        lerComanda42();
        modelo.pagar(FormaPagamento.PIX);

        assertThat(servico.chamadas).isEmpty();
        assertThat(modelo.mensagemProperty().get()).contains("aguarda a aprovação");
    }

    @Test
    void gerenteAprovaComJustificativaEOSeuPin() {
        modelo.fecharCaixa(contagem("140,00"));
        modelo.fecharComJustificativa("Troco dado a mais");

        modelo.decidirFechamento(DecisaoFechamentoCaixa.APROVADO, "", Map.of());
        assertThat(modelo.mensagemProperty().get()).contains("justificativa da aprovação");

        modelo.decidirFechamento(DecisaoFechamentoCaixa.APROVADO, "Conferido com o operador", Map.of());

        assertThat(pinsPedidos).containsExactly("Aprovar o fechamento do caixa");
        assertThat(servico.ultimoAutorizador).contains("9999");
        assertThat(servico.chamadas).last().asString().startsWith("decidir APROVADO Conferido com o operador");
        assertThat(saida.saidas).containsExactly("relatorio Carla");
        assertThat(modelo.sessaoCaixaProperty().get()).isNull();
    }

    @Test
    void gerenteCorrigeAContagemComParecer() {
        modelo.fecharCaixa(contagem("140,00"));
        modelo.fecharComJustificativa("Não sei");

        modelo.decidirFechamento(DecisaoFechamentoCaixa.CORRIGIDO, "R$ 40 eram do cartão", contagem("100,00"));

        assertThat(servico.chamadas).last().asString().contains("CORRIGIDO").contains("valor=100.00");
    }

    @Test
    void gerenteDecideEmOutroTerminalEOCaixaImprimeELibera() {
        modelo.fecharCaixa(contagem("140,00"));
        modelo.fecharComJustificativa("Troco dado a mais");
        UUID sessao = modelo.sessaoCaixaProperty().get().id();

        modelo.fechamentoDecidido(UUID.randomUUID(), DecisaoFechamentoCaixa.APROVADO);
        assertThat(saida.saidas).as("aviso de outro caixa não mexe neste").isEmpty();

        modelo.fechamentoDecidido(sessao, DecisaoFechamentoCaixa.CORRIGIDO);

        assertThat(saida.saidas).containsExactly("relatorio Carla");
        assertThat(modelo.sessaoCaixaProperty().get()).isNull();
        assertThat(modelo.mensagemProperty().get()).contains("corrigido pelo gerente");
    }

    @Test
    void decisaoTomadaNesteTerminalNaoImprimeDuasVezes() {
        modelo.fecharCaixa(contagem("140,00"));
        modelo.fecharComJustificativa("Troco dado a mais");
        UUID sessao = modelo.sessaoCaixaProperty().get().id();

        modelo.decidirFechamento(DecisaoFechamentoCaixa.APROVADO, "Conferido", Map.of());
        modelo.fechamentoDecidido(sessao, DecisaoFechamentoCaixa.APROVADO);

        assertThat(saida.saidas).containsExactly("relatorio Carla");
    }

    @Test
    void reabreComandaFechadaComPinDoGerenteEAMostraParaCorrigir() {
        List<List<ComandaResumo>> oferecidas = new ArrayList<>();
        modelo.buscarFechadas(oferecidas::add);
        assertThat(oferecidas).as("nada fechado ainda").isEmpty();
        assertThat(modelo.mensagemProperty().get()).contains("Nenhuma comanda fechada");

        servico.comanda = comanda(servico.comanda.pagamentos(), BigDecimal.ZERO, StatusComanda.FECHADA);
        modelo.buscarFechadas(oferecidas::add);
        ComandaResumo fechada = oferecidas.getFirst().getFirst();

        modelo.reabrir(fechada, " ");
        assertThat(servico.chamadas).doesNotContain("reabrir  ");
        assertThat(modelo.mensagemProperty().get()).isEqualTo("Informe o motivo da reabertura.");

        modelo.reabrir(fechada, "Pagou no débito");

        assertThat(pinsPedidos).containsExactly("Reabrir a comanda 42");
        assertThat(servico.ultimoAutorizador).contains("9999");
        assertThat(servico.chamadas).contains("reabrir Pagou no débito");
        assertThat(modelo.comandaProperty().get().status()).isEqualTo(StatusComanda.ABERTA);
        assertThat(modelo.mensagemProperty().get()).contains("reaberta");
    }

    @Test
    void recontarCancelaOFechamento() {
        modelo.fecharCaixa(contagem("140,00"));

        modelo.cancelarFechamento();

        assertThat(modelo.divergenciaProperty().get()).isNull();
        assertThat(modelo.sessaoCaixaProperty().get().status()).isEqualTo(StatusSessaoCaixa.ABERTA);
    }

    private static Map<FormaPagamento, String> contagem(String dinheiro) {
        Map<FormaPagamento, String> contagem = new EnumMap<>(FormaPagamento.class);
        contagem.put(FormaPagamento.DINHEIRO, dinheiro);
        contagem.put(FormaPagamento.PIX, "");
        return contagem;
    }

    static SessaoCaixa pendente(SessaoCaixa sessao, ConferenciaCaixa conferencia) {
        return new SessaoCaixa(
                sessao.id(),
                sessao.terminalId(),
                sessao.operadorId(),
                StatusSessaoCaixa.AGUARDANDO_APROVACAO,
                sessao.abertaEm(),
                Instant.now(),
                sessao.fundoTroco(),
                0,
                BigDecimal.ZERO,
                List.of(),
                conferencia);
    }

    @Test
    void sangriaSemPermissaoPedePinEAbreAGaveta() {
        servico.sessao = sessao(new BigDecimal("100.00"));
        modelo.carregar();

        modelo.sangria("50", "Depósito");

        assertThat(pinsPedidos).containsExactly("Sangria");
        assertThat(servico.chamadas).contains("sangria 50.00");
        assertThat(saida.saidas).containsExactly("gaveta");
    }

    @Test
    void valorInvalidoNaoVaiAoServidor() {
        lerComanda42();
        modelo.valorPagamentoProperty().set("abc");

        modelo.pagar(FormaPagamento.PIX);

        assertThat(servico.chamadas).isEmpty();
        assertThat(modelo.mensagemDeErroProperty().get()).isTrue();
    }

    private void lerComanda42() {
        modelo.numeroDigitadoProperty().set("42");
        modelo.lerComanda();
    }

    static SessaoCaixa sessao(BigDecimal fundo) {
        return new SessaoCaixa(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                StatusSessaoCaixa.ABERTA,
                Instant.now(),
                null,
                fundo,
                0,
                BigDecimal.ZERO,
                List.of(),
                null);
    }

    static Comanda comanda(List<Pagamento> pagamentos, BigDecimal desconto, StatusComanda status) {
        BigDecimal total = new BigDecimal("44.85").subtract(desconto);
        BigDecimal pago = pagamentos.stream().map(Pagamento::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal troco = pagamentos.stream().map(Pagamento::troco).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<ItemComanda> itens = List.of(
                new ItemComanda(
                        UUID.randomUUID(),
                        TipoItem.PESADO,
                        UUID.randomUUID(),
                        "Buffet",
                        520,
                        new BigDecimal("69.90"),
                        null,
                        null,
                        new BigDecimal("36.35"),
                        Instant.now(),
                        UUID.randomUUID(),
                        false,
                        null),
                new ItemComanda(
                        UUID.randomUUID(),
                        TipoItem.UNITARIO,
                        UUID.randomUUID(),
                        "Suco",
                        null,
                        null,
                        1,
                        new BigDecimal("8.50"),
                        new BigDecimal("8.50"),
                        Instant.now(),
                        UUID.randomUUID(),
                        false,
                        null));
        return new Comanda(
                COMANDA,
                42,
                status,
                Instant.now(),
                status == StatusComanda.FECHADA ? Instant.now() : null,
                itens,
                pagamentos,
                new BigDecimal("44.85"),
                desconto,
                total,
                pago,
                total.subtract(pago).max(BigDecimal.ZERO),
                troco,
                null,
                null,
                1);
    }
}
