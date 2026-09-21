package com.suxberger.erp.servidor.financeiro.interno;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.financeiro.AprovarFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.FechamentoAguardando;
import com.suxberger.erp.contrato.financeiro.ResumoPorForma;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.contrato.financeiro.StatusSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ValorPorForma;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.acesso.NomesDeAcesso;
import com.suxberger.erp.servidor.plataforma.Auditoria;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.vendas.CaixaDoTerminal;
import com.suxberger.erp.servidor.vendas.ComandaFechada;
import com.suxberger.erp.servidor.vendas.ComandaReaberta;
import com.suxberger.erp.servidor.vendas.ComandasAbertasApi;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sessão de caixa (seção 4.3 do plano): abertura com fundo de troco, recebimentos das comandas fechadas, sangrias,
 * suprimentos e fechamento com conferência esperado × contado.
 *
 * <p>O caixa só bate se cada forma de pagamento bater. Se não bater, o operador justifica e o fechamento fica
 * aguardando um gerente, que aprova (com justificativa) ou corrige a contagem (com parecer).
 */
@Service
@Transactional
class CaixaService implements CaixaDoTerminal {

    private static final List<StatusSessaoCaixa> NAO_FECHADAS =
            List.of(StatusSessaoCaixa.ABERTA, StatusSessaoCaixa.AGUARDANDO_APROVACAO);

    private final SessaoDeCaixaRepository sessoes;
    private final Movimentos movimentos;
    private final Conferencias conferencias;
    private final AcessoApi acesso;
    private final NomesDeAcesso nomes;
    private final Auditoria auditoria;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;
    private final ComandasAbertasApi comandasAbertas;

    CaixaService(
            SessaoDeCaixaRepository sessoes,
            Movimentos movimentos,
            Conferencias conferencias,
            AcessoApi acesso,
            NomesDeAcesso nomes,
            Auditoria auditoria,
            ApplicationEventPublisher eventos,
            Clock relogio,
            ComandasAbertasApi comandasAbertas) {
        this.sessoes = sessoes;
        this.movimentos = movimentos;
        this.conferencias = conferencias;
        this.acesso = acesso;
        this.nomes = nomes;
        this.auditoria = auditoria;
        this.eventos = eventos;
        this.relogio = relogio;
        this.comandasAbertas = comandasAbertas;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> sessaoAberta(UUID terminalId) {
        return sessoes.findByTerminalIdAndStatus(terminalId, StatusSessaoCaixa.ABERTA)
                .map(SessaoDeCaixa::getId);
    }

    SessaoCaixa abrir(BigDecimal fundoTroco) {
        UUID terminal = acesso.terminalAtual();
        sessoes.findFirstByTerminalIdAndStatusIn(terminal, NAO_FECHADAS).ifPresent(s -> {
            throw s.getStatus() == StatusSessaoCaixa.ABERTA
                    ? jaAberto()
                    : new ErroNegocioException(
                            CodigoErro.CAIXA_AGUARDANDO_APROVACAO,
                            "O fechamento anterior deste caixa aguarda a aprovação de um gerente.");
        });
        SessaoDeCaixa sessao = sessoes.save(
                new SessaoDeCaixa(terminal, acesso.operadorAtual().orElseThrow(), fundoTroco, relogio.instant()));
        try {
            sessoes.flush();
        } catch (DataIntegrityViolationException e) {
            throw jaAberto();
        }
        auditoria.registrar("ABRIR_CAIXA", "SessaoCaixa", sessao.getId(), Map.of("fundoTroco", fundoTroco));
        return paraDto(sessao);
    }

    /** A sessão deste terminal ainda não fechada: aberta ou aguardando aprovação. */
    @Transactional(readOnly = true)
    SessaoCaixa atual() {
        return sessoes.findFirstByTerminalIdAndStatusIn(acesso.terminalAtual(), NAO_FECHADAS)
                .map(this::paraDto)
                .orElseThrow(() ->
                        new ErroNegocioException(CodigoErro.CAIXA_FECHADO, "O caixa deste terminal está fechado."));
    }

    @Transactional(readOnly = true)
    List<FechamentoAguardando> aguardandoAprovacao() {
        return sessoes.findByStatusOrderByFechadaEmAsc(StatusSessaoCaixa.AGUARDANDO_APROVACAO).stream()
                .map(s -> new FechamentoAguardando(
                        paraDto(s), nomes.terminal(s.getTerminalId()), nomes.operador(s.getOperadorId())))
                .toList();
    }

    /** Conferência de uma sessão já fechada (ou aguardando), para o relatório. */
    @Transactional(readOnly = true)
    ConferenciaCaixa conferenciaDe(UUID sessaoId) {
        SessaoDeCaixa sessao = sessoes.findById(sessaoId)
                .orElseThrow(() ->
                        new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Sessão de caixa não encontrada."));
        return conferencia(sessao, conferencias.linhas(sessaoId), conferencias.fechamento(sessaoId));
    }

    SessaoCaixa sangria(UUID sessaoId, BigDecimal valor, String motivo) {
        SessaoDeCaixa sessao = abertaNesteTerminal(sessaoId);
        BigDecimal emDinheiro = esperado(sessao, FormaPagamento.DINHEIRO);
        if (valor.compareTo(emDinheiro) > 0) {
            throw new ErroNegocioException(
                    CodigoErro.SALDO_INSUFICIENTE,
                    "Sangria maior que o dinheiro esperado no caixa (" + emDinheiro + ").");
        }
        movimentos.registrar(
                sessaoId,
                TipoMovimento.SANGRIA,
                FormaPagamento.DINHEIRO,
                valor,
                null,
                null,
                motivo,
                operador(),
                relogio.instant());
        auditoria.registrar(
                "SANGRIA",
                "SessaoCaixa",
                Optional.of(sessaoId),
                acesso.autorizador(),
                Map.of("valor", valor, "motivo", motivo));
        return paraDto(sessao);
    }

    SessaoCaixa suprimento(UUID sessaoId, BigDecimal valor, String motivo) {
        SessaoDeCaixa sessao = abertaNesteTerminal(sessaoId);
        movimentos.registrar(
                sessaoId,
                TipoMovimento.SUPRIMENTO,
                FormaPagamento.DINHEIRO,
                valor,
                null,
                null,
                motivo,
                operador(),
                relogio.instant());
        auditoria.registrar("SUPRIMENTO", "SessaoCaixa", sessaoId, Map.of("valor", valor, "motivo", motivo));
        return paraDto(sessao);
    }

    /** Confere a contagem sem fechar nada: mostra ao operador se o caixa bate, forma por forma. */
    @Transactional(readOnly = true)
    ConferenciaCaixa conferir(UUID sessaoId, List<ValorPorForma> contado) {
        SessaoDeCaixa sessao = abertaNesteTerminal(sessaoId);
        exigirSemComandaAbertaPendente(sessao);
        List<ConferenciaCaixa.Linha> linhas = comparar(sessao, contagem(contado), Optional.empty());
        return conferencia(sessao, linhas, Optional.empty());
    }

    /**
     * Fecha o caixa. Se alguma forma não bater, exige a justificativa do operador e deixa o fechamento aguardando a
     * aprovação de um gerente (o caixa continua sem aceitar vendas).
     */
    ConferenciaCaixa fechar(UUID sessaoId, List<ValorPorForma> contado, String justificativa) {
        SessaoDeCaixa sessao = abertaNesteTerminal(sessaoId);
        exigirSemComandaAbertaPendente(sessao);
        List<ConferenciaCaixa.Linha> linhas = comparar(sessao, contagem(contado), Optional.empty());
        boolean divergente = linhas.stream().anyMatch(l -> !l.bate());
        String motivo = justificativa == null ? null : justificativa.strip();
        if (divergente && (motivo == null || motivo.isEmpty())) {
            throw new ErroNegocioException(
                    CodigoErro.JUSTIFICATIVA_OBRIGATORIA,
                    "O caixa não bateu em " + formasDivergentes(linhas) + ". Escreva o que aconteceu.");
        }
        conferencias.gravarLinhas(sessaoId, linhas);
        conferencias.registrarContagem(sessaoId, divergente, motivo, operador(), relogio.instant());
        BigDecimal diferenca = diferencaTotal(linhas);
        if (divergente) {
            sessao.aguardarAprovacao(operador(), relogio.instant());
            auditoria.registrar(
                    "CAIXA_NAO_BATEU",
                    "SessaoCaixa",
                    sessaoId,
                    Map.of("diferenca", diferenca, "formas", formasDivergentes(linhas), "justificativa", motivo));
            eventos.publishEvent(new CaixaAguardandoAprovacaoInterno(sessaoId, sessao.getTerminalId(), diferenca));
        } else {
            sessao.fechar(operador(), relogio.instant());
            auditoria.registrar("FECHAR_CAIXA", "SessaoCaixa", sessaoId, Map.of("diferenca", diferenca));
        }
        return conferencia(sessao, linhas, conferencias.fechamento(sessaoId));
    }

    /**
     * Decisão do gerente sobre um caixa que não bateu: aprovar (aceita a contagem com a diferença) ou corrigir (informa
     * a contagem certa; a do operador fica registrada). Pode ser feita de qualquer terminal.
     */
    ConferenciaCaixa aprovar(UUID sessaoId, AprovarFechamentoCaixa pedido) {
        SessaoDeCaixa sessao = sessoes.findById(sessaoId)
                .orElseThrow(() ->
                        new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Sessão de caixa não encontrada."));
        sessao.exigirAguardandoAprovacao();
        UUID aprovador = acesso.autorizador().or(acesso::operadorAtual).orElseThrow();
        List<ConferenciaCaixa.Linha> linhas = conferencias.linhas(sessaoId);
        if (pedido.decisao() == DecisaoFechamentoCaixa.CORRIGIDO) {
            if (pedido.contadoCorrigido() == null || pedido.contadoCorrigido().isEmpty()) {
                throw new ErroNegocioException(
                        CodigoErro.REQUISICAO_INVALIDA, "Informe a contagem correta para corrigir o fechamento.");
            }
            Map<FormaPagamento, BigDecimal> doOperador = new EnumMap<>(FormaPagamento.class);
            linhas.forEach(l -> doOperador.put(l.forma(), l.contadoPeloOperador()));
            linhas = comparar(sessao, contagem(pedido.contadoCorrigido()), Optional.of(doOperador));
            conferencias.gravarLinhas(sessaoId, linhas);
        }
        conferencias.registrarDecisao(
                sessaoId, pedido.decisao(), pedido.parecer().strip(), aprovador, relogio.instant());
        sessao.concluirAprovacao();
        eventos.publishEvent(new CaixaFechamentoDecididoInterno(sessaoId, sessao.getTerminalId(), pedido.decisao()));
        Map<String, Object> detalhes = new HashMap<>();
        detalhes.put("decisao", pedido.decisao().name());
        detalhes.put("parecer", pedido.parecer().strip());
        detalhes.put("diferenca", diferencaTotal(linhas));
        auditoria.registrar(
                pedido.decisao() == DecisaoFechamentoCaixa.APROVADO
                        ? "APROVAR_FECHAMENTO_CAIXA"
                        : "CORRIGIR_FECHAMENTO_CAIXA",
                "SessaoCaixa",
                Optional.of(sessaoId),
                Optional.of(aprovador),
                detalhes);
        return conferencia(sessao, linhas, conferencias.fechamento(sessaoId));
    }

    /** Recebimentos da comanda fechada, na sessão em que ela fechou. Idempotente: reenvio não duplica. */
    @ApplicationModuleListener
    void comandaFechada(ComandaFechada evento) {
        for (ComandaFechada.Recebimento recebimento : evento.recebimentos()) {
            movimentos.registrar(
                    evento.sessaoCaixaId(),
                    TipoMovimento.VENDA,
                    recebimento.forma(),
                    recebimento.valor(),
                    evento.comandaId(),
                    evento.fechamento(),
                    null,
                    evento.operadorId(),
                    evento.fechadaEm());
        }
    }

    /** Estorna os recebimentos do fechamento desfeito pela reabertura, na mesma sessão. Idempotente. */
    @ApplicationModuleListener
    void comandaReaberta(ComandaReaberta evento) {
        for (ComandaFechada.Recebimento recebimento : evento.recebimentos()) {
            movimentos.registrar(
                    evento.sessaoCaixaId(),
                    TipoMovimento.ESTORNO,
                    recebimento.forma(),
                    recebimento.valor(),
                    evento.comandaId(),
                    evento.fechamento(),
                    "Reabertura da comanda " + evento.numero() + ": " + evento.motivo(),
                    evento.operadorId(),
                    evento.reabertaEm());
        }
    }

    // ---- conferência ----

    /**
     * Esperado × contado por forma. Entram todas as formas com valor esperado ou contado, e sempre o dinheiro.
     *
     * @param contadoPeloOperador na correção do gerente: a contagem original do operador, que fica registrada
     */
    private List<ConferenciaCaixa.Linha> comparar(
            SessaoDeCaixa sessao,
            Map<FormaPagamento, BigDecimal> contado,
            Optional<Map<FormaPagamento, BigDecimal>> contadoPeloOperador) {
        List<ResumoPorForma> resumo = resumo(sessao);
        List<ConferenciaCaixa.Linha> linhas = new ArrayList<>();
        for (FormaPagamento forma : FormaPagamento.values()) {
            BigDecimal esperado = resumo.stream()
                    .filter(r -> r.forma() == forma)
                    .map(ResumoPorForma::esperado)
                    .findFirst()
                    .orElse(zero());
            BigDecimal contadoNaForma = contado.getOrDefault(forma, zero()).setScale(2);
            BigDecimal operador = contadoPeloOperador
                    .map(m -> m.getOrDefault(forma, zero()).setScale(2))
                    .orElse(contadoNaForma);
            if (esperado.signum() == 0
                    && contadoNaForma.signum() == 0
                    && operador.signum() == 0
                    && forma != FormaPagamento.DINHEIRO) {
                continue;
            }
            linhas.add(new ConferenciaCaixa.Linha(
                    forma, esperado, contadoNaForma, contadoNaForma.subtract(esperado), operador));
        }
        return linhas;
    }

    private ConferenciaCaixa conferencia(
            SessaoDeCaixa sessao, List<ConferenciaCaixa.Linha> linhas, Optional<Conferencias.Fechamento> fechamento) {
        return new ConferenciaCaixa(
                sessao.getId(),
                sessao.getStatus(),
                sessao.getAbertaEm(),
                sessao.getFechadaEm(),
                sessao.getFundoTroco(),
                movimentos.comandasFechadas(sessao.getId()),
                linhas,
                linhas.stream().anyMatch(l -> !l.bate()),
                diferencaTotal(linhas),
                fechamento.map(Conferencias.Fechamento::justificativa).orElse(null),
                fechamento.map(Conferencias.Fechamento::decisao).orElse(null),
                fechamento.map(Conferencias.Fechamento::parecer).orElse(null));
    }

    private static Map<FormaPagamento, BigDecimal> contagem(List<ValorPorForma> contado) {
        Map<FormaPagamento, BigDecimal> contagem = new EnumMap<>(FormaPagamento.class);
        contado.forEach(v -> contagem.merge(v.forma(), v.valor(), BigDecimal::add));
        return contagem;
    }

    private static BigDecimal diferencaTotal(List<ConferenciaCaixa.Linha> linhas) {
        return linhas.stream().map(ConferenciaCaixa.Linha::diferenca).reduce(zero(), BigDecimal::add);
    }

    private static String formasDivergentes(List<ConferenciaCaixa.Linha> linhas) {
        return String.join(
                ", ",
                linhas.stream()
                        .filter(l -> !l.bate())
                        .map(l -> l.forma().name())
                        .toList());
    }

    // ---- apoio ----

    /**
     * Bloqueia o fechamento do caixa em duas situações:
     *
     * <ol>
     *   <li>existe comanda aberta com pagamento lançado nesta sessão: o dinheiro recebido ficaria fora da
     *       conferência;
     *   <li>esta é a última sessão de caixa aberta do restaurante e existe qualquer comanda aberta: ninguém mais
     *       poderia cobrá-la.
     * </ol>
     */
    private void exigirSemComandaAbertaPendente(SessaoDeCaixa sessao) {
        List<Integer> comPagamentoNaoFechadas = comandasAbertas.numerosComPagamentoNaSessao(sessao.getId());
        if (!comPagamentoNaoFechadas.isEmpty()) {
            boolean singular = comPagamentoNaoFechadas.size() == 1;
            throw new ErroNegocioException(
                    CodigoErro.CAIXA_COM_COMANDA_ABERTA,
                    (singular ? "A comanda " : "As comandas ") + numeros(comPagamentoNaoFechadas)
                            + (singular
                                    ? " tem pagamento lançado neste caixa e não foi fechada. Feche a comanda (F12)"
                                    : " têm pagamento lançado neste caixa e não foram fechadas. Feche as comandas"
                                            + " (F12)")
                            + " ou remova os pagamentos antes de fechar o caixa.");
        }
        if (sessoes.countByStatus(StatusSessaoCaixa.ABERTA) == 1) {
            List<Integer> abertas = comandasAbertas.numerosAbertas();
            if (!abertas.isEmpty()) {
                boolean singular = abertas.size() == 1;
                throw new ErroNegocioException(
                        CodigoErro.CAIXA_COM_COMANDA_ABERTA,
                        "Este é o último caixa aberto e ainda há "
                                + (singular ? "uma comanda aberta (" : "comandas abertas (")
                                + numeros(abertas) + "). Feche ou cancele " + (singular ? "a comanda" : "as comandas")
                                + " antes de fechar o caixa.");
            }
        }
    }

    private static String numeros(List<Integer> numeros) {
        return numeros.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }

    private SessaoDeCaixa abertaNesteTerminal(UUID sessaoId) {
        SessaoDeCaixa sessao = sessoes.findById(sessaoId)
                .orElseThrow(() ->
                        new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Sessão de caixa não encontrada."));
        sessao.exigirAbertaNo(acesso.terminalAtual());
        return sessao;
    }

    private List<ResumoPorForma> resumo(SessaoDeCaixa sessao) {
        Map<FormaPagamento, BigDecimal[]> porForma = new EnumMap<>(FormaPagamento.class);
        porForma.put(FormaPagamento.DINHEIRO, zeros());
        for (Movimentos.Total total : movimentos.totais(sessao.getId())) {
            BigDecimal[] valores = porForma.computeIfAbsent(total.forma(), f -> zeros());
            switch (total.tipo()) {
                case VENDA -> valores[0] = valores[0].add(total.valor());
                case SUPRIMENTO -> valores[1] = valores[1].add(total.valor());
                case ESTORNO -> valores[0] = valores[0].subtract(total.valor());
                case SANGRIA -> valores[2] = valores[2].add(total.valor());
            }
        }
        return porForma.entrySet().stream()
                .map(e -> {
                    BigDecimal[] v = e.getValue();
                    BigDecimal fundo = e.getKey() == FormaPagamento.DINHEIRO ? sessao.getFundoTroco() : BigDecimal.ZERO;
                    BigDecimal esperado =
                            fundo.add(v[0]).add(v[1]).subtract(v[2]).setScale(2);
                    return new ResumoPorForma(e.getKey(), v[0], v[1], v[2], esperado);
                })
                .toList();
    }

    private BigDecimal esperado(SessaoDeCaixa sessao, FormaPagamento forma) {
        return resumo(sessao).stream()
                .filter(r -> r.forma() == forma)
                .map(ResumoPorForma::esperado)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }

    private SessaoCaixa paraDto(SessaoDeCaixa sessao) {
        List<ResumoPorForma> resumo = resumo(sessao);
        ConferenciaCaixa pendente = sessao.getStatus() == StatusSessaoCaixa.AGUARDANDO_APROVACAO
                ? conferencia(sessao, conferencias.linhas(sessao.getId()), conferencias.fechamento(sessao.getId()))
                : null;
        return new SessaoCaixa(
                sessao.getId(),
                sessao.getTerminalId(),
                sessao.getOperadorId(),
                sessao.getStatus(),
                sessao.getAbertaEm(),
                sessao.getFechadaEm(),
                sessao.getFundoTroco(),
                movimentos.comandasFechadas(sessao.getId()),
                resumo.stream().map(ResumoPorForma::vendas).reduce(BigDecimal.ZERO, BigDecimal::add),
                resumo,
                pendente);
    }

    private UUID operador() {
        return acesso.operadorAtual().orElseThrow();
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2);
    }

    private static BigDecimal[] zeros() {
        return new BigDecimal[] {zero(), zero(), zero()};
    }

    private static ErroNegocioException jaAberto() {
        return new ErroNegocioException(CodigoErro.CAIXA_JA_ABERTO, "O caixa deste terminal já está aberto.");
    }
}
