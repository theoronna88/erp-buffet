package com.suxberger.erp.servidor.financeiro.interno;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.ResumoPorForma;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.contrato.financeiro.StatusSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ValorPorForma;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.plataforma.Auditoria;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.vendas.CaixaDoTerminal;
import com.suxberger.erp.servidor.vendas.ComandaFechada;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sessão de caixa (seção 4.3 do plano): abertura com fundo de troco, recebimentos das comandas fechadas, sangrias,
 * suprimentos e fechamento com conferência esperado × contado.
 */
@Service
@Transactional
class CaixaService implements CaixaDoTerminal {

    private final SessaoDeCaixaRepository sessoes;
    private final Movimentos movimentos;
    private final AcessoApi acesso;
    private final Auditoria auditoria;
    private final Clock relogio;

    CaixaService(
            SessaoDeCaixaRepository sessoes,
            Movimentos movimentos,
            AcessoApi acesso,
            Auditoria auditoria,
            Clock relogio) {
        this.sessoes = sessoes;
        this.movimentos = movimentos;
        this.acesso = acesso;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> sessaoAberta(UUID terminalId) {
        return sessoes.findByTerminalIdAndStatus(terminalId, StatusSessaoCaixa.ABERTA)
                .map(SessaoDeCaixa::getId);
    }

    SessaoCaixa abrir(BigDecimal fundoTroco) {
        UUID terminal = acesso.terminalAtual();
        if (sessaoAberta(terminal).isPresent()) {
            throw jaAberto();
        }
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

    @Transactional(readOnly = true)
    SessaoCaixa atual() {
        return sessoes.findByTerminalIdAndStatus(acesso.terminalAtual(), StatusSessaoCaixa.ABERTA)
                .map(this::paraDto)
                .orElseThrow(() ->
                        new ErroNegocioException(CodigoErro.CAIXA_FECHADO, "O caixa deste terminal está fechado."));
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
                motivo,
                operador(),
                relogio.instant());
        auditoria.registrar("SUPRIMENTO", "SessaoCaixa", sessaoId, Map.of("valor", valor, "motivo", motivo));
        return paraDto(sessao);
    }

    ConferenciaCaixa fechar(UUID sessaoId, List<ValorPorForma> contado) {
        SessaoDeCaixa sessao = abertaNesteTerminal(sessaoId);
        Map<FormaPagamento, BigDecimal> contagem = new EnumMap<>(FormaPagamento.class);
        contado.forEach(v -> contagem.merge(v.forma(), v.valor(), BigDecimal::add));
        List<ResumoPorForma> resumo = resumo(sessao);
        List<ConferenciaCaixa.Linha> linhas = new ArrayList<>();
        for (FormaPagamento forma : FormaPagamento.values()) {
            BigDecimal esperado = resumo.stream()
                    .filter(r -> r.forma() == forma)
                    .map(ResumoPorForma::esperado)
                    .findFirst()
                    .orElse(BigDecimal.ZERO.setScale(2));
            BigDecimal contadoNaForma =
                    contagem.getOrDefault(forma, BigDecimal.ZERO).setScale(2);
            if (esperado.signum() == 0 && contadoNaForma.signum() == 0 && forma != FormaPagamento.DINHEIRO) {
                continue;
            }
            movimentos.gravarConferencia(sessaoId, forma, esperado, contadoNaForma);
            linhas.add(new ConferenciaCaixa.Linha(forma, esperado, contadoNaForma, contadoNaForma.subtract(esperado)));
        }
        sessao.fechar(operador(), relogio.instant());
        BigDecimal diferenca =
                linhas.stream().map(ConferenciaCaixa.Linha::diferenca).reduce(BigDecimal.ZERO, BigDecimal::add);
        auditoria.registrar("FECHAR_CAIXA", "SessaoCaixa", sessaoId, Map.of("diferenca", diferenca));
        return new ConferenciaCaixa(
                sessaoId,
                sessao.getAbertaEm(),
                sessao.getFechadaEm(),
                sessao.getFundoTroco(),
                movimentos.comandasFechadas(sessaoId),
                linhas,
                diferenca);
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
                    null,
                    evento.operadorId(),
                    evento.fechadaEm());
        }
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
                case SANGRIA, ESTORNO -> valores[2] = valores[2].add(total.valor());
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
                resumo);
    }

    private UUID operador() {
        return acesso.operadorAtual().orElseThrow();
    }

    private static BigDecimal[] zeros() {
        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        return new BigDecimal[] {zero, zero, zero};
    }

    private static ErroNegocioException jaAberto() {
        return new ErroNegocioException(CodigoErro.CAIXA_JA_ABERTO, "O caixa deste terminal já está aberto.");
    }
}
