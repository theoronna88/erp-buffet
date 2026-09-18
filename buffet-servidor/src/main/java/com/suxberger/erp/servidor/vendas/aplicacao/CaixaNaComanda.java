package com.suxberger.erp.servidor.vendas.aplicacao;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.plataforma.Auditoria;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.vendas.CaixaDoTerminal;
import com.suxberger.erp.servidor.vendas.ComandaCancelada;
import com.suxberger.erp.servidor.vendas.ComandaFechada;
import com.suxberger.erp.servidor.vendas.dominio.Autor;
import com.suxberger.erp.servidor.vendas.dominio.Comanda;
import com.suxberger.erp.servidor.vendas.dominio.ComandaRepositorio;
import com.suxberger.erp.servidor.vendas.dominio.Dinheiro;
import com.suxberger.erp.servidor.vendas.dominio.DocumentoConsumidor;
import com.suxberger.erp.servidor.vendas.dominio.ItemComanda;
import com.suxberger.erp.servidor.vendas.dominio.Pagamento;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso do caixa sobre a comanda: pagamentos, desconto, cancelamentos e fechamento. */
@Service
@Transactional
public class CaixaNaComanda {

    private final ComandaRepositorio comandas;
    private final AcessoApi acesso;
    private final CaixaDoTerminal caixa;
    private final Auditoria auditoria;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    CaixaNaComanda(
            ComandaRepositorio comandas,
            AcessoApi acesso,
            CaixaDoTerminal caixa,
            Auditoria auditoria,
            ApplicationEventPublisher eventos,
            Clock relogio) {
        this.comandas = comandas;
        this.acesso = acesso;
        this.caixa = caixa;
        this.auditoria = auditoria;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /** Exige o caixa deste terminal aberto (com o fundo de troco confirmado). */
    public Comanda registrarPagamento(UUID comandaId, FormaPagamento forma, BigDecimal valor) {
        exigirCaixaAberto("receber pagamentos");
        return alterar(comandaId, c -> c.registrarPagamento(forma, new Dinheiro(valor), autor(), relogio.instant()));
    }

    public Comanda removerPagamento(UUID comandaId, UUID pagamentoId) {
        exigirCaixaAberto("alterar pagamentos");
        return alterar(comandaId, c -> c.removerPagamento(pagamentoId));
    }

    public Comanda aplicarDesconto(UUID comandaId, BigDecimal valor, String motivo) {
        exigirCaixaAberto("dar desconto");
        Comanda comanda = alterar(comandaId, c -> c.aplicarDesconto(new Dinheiro(valor)));
        auditoria.registrar(
                "DAR_DESCONTO",
                "Comanda",
                Optional.of(comandaId),
                acesso.autorizador(),
                Map.of("numero", comanda.getNumero(), "valor", valor, "motivo", motivo));
        return comanda;
    }

    public Comanda cancelarItem(UUID comandaId, UUID itemId, String motivo) {
        Comanda comanda = alterar(
                comandaId, c -> c.cancelarItem(itemId, motivo, autor(), acesso.autorizador(), relogio.instant()));
        ItemComanda item = comanda.getItens().stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow();
        auditoria.registrar(
                "CANCELAR_ITEM",
                "Comanda",
                Optional.of(comandaId),
                acesso.autorizador(),
                Map.of(
                        "numero", comanda.getNumero(),
                        "itemId", itemId,
                        "descricao", item.getDescricao(),
                        "valor", item.getValorTotal().valor(),
                        "motivo", motivo));
        return comanda;
    }

    /** Fecha a comanda paga. Exige sessão de caixa aberta neste terminal. Idempotente pela chave da requisição. */
    public Comanda fechar(UUID comandaId, Optional<String> documento, Optional<TipoDocumentoFiscal> tipoDocumento) {
        UUID sessao = exigirCaixaAberto("fechar comandas");
        Optional<DocumentoConsumidor> consumidor =
                documento.filter(d -> !d.isBlank()).map(DocumentoConsumidor::new);
        Comanda comanda = alterar(comandaId, c -> c.fechar(autor(), consumidor, tipoDocumento, relogio.instant()));
        eventos.publishEvent(fechada(comanda, sessao));
        return comanda;
    }

    public Comanda cancelar(UUID comandaId, String motivo) {
        Comanda comanda = alterar(comandaId, c -> c.cancelar(motivo, autor(), acesso.autorizador(), relogio.instant()));
        auditoria.registrar(
                "CANCELAR_COMANDA",
                "Comanda",
                Optional.of(comandaId),
                acesso.autorizador(),
                Map.of("numero", comanda.getNumero(), "total", comanda.total().valor(), "motivo", motivo));
        eventos.publishEvent(new ComandaCancelada(comandaId, comanda.getNumero(), motivo));
        return comanda;
    }

    /** Operações de caixa só com a sessão de caixa deste terminal aberta. */
    private UUID exigirCaixaAberto(String operacao) {
        return caixa.sessaoAberta(acesso.terminalAtual())
                .orElseThrow(() -> new ErroNegocioException(
                        CodigoErro.CAIXA_FECHADO, "Abra o caixa deste terminal antes de " + operacao + "."));
    }

    private Comanda alterar(UUID comandaId, Consumer<Comanda> alteracao) {
        Comanda comanda = comandas.porId(comandaId)
                .orElseThrow(
                        () -> new ErroNegocioException(CodigoErro.COMANDA_NAO_ENCONTRADA, "Comanda não encontrada."));
        alteracao.accept(comanda);
        comandas.salvar(comanda);
        try {
            comandas.sincronizar();
        } catch (OptimisticLockingFailureException e) {
            throw new ErroNegocioException(
                    CodigoErro.COMANDA_ALTERADA, "A comanda " + comanda.getNumero() + " foi alterada. Tente de novo.");
        }
        eventos.publishEvent(new ComandaAlteradaInterna(comanda.getId(), comanda.getNumero()));
        return comanda;
    }

    private static ComandaFechada fechada(Comanda comanda, UUID sessao) {
        Map<FormaPagamento, Dinheiro> porForma = new EnumMap<>(FormaPagamento.class);
        for (Pagamento pagamento : comanda.getPagamentos()) {
            porForma.merge(pagamento.getForma(), pagamento.getValor(), Dinheiro::mais);
        }
        List<ComandaFechada.Recebimento> recebimentos = porForma.entrySet().stream()
                .map(e ->
                        new ComandaFechada.Recebimento(e.getKey(), e.getValue().valor()))
                .toList();
        return new ComandaFechada(
                comanda.getId(),
                comanda.getNumero(),
                comanda.getTerminalFechamentoId().orElseThrow(),
                comanda.getFechadaPorOperadorId().orElseThrow(),
                sessao,
                comanda.getFechadaEm().orElseThrow(),
                comanda.total().valor(),
                comanda.troco().valor(),
                recebimentos,
                comanda.getDocumentoConsumidor().orElse(null),
                comanda.getTipoDocumentoFiscalSolicitado().orElse(TipoDocumentoFiscal.CUPOM));
    }

    private Autor autor() {
        return new Autor(acesso.operadorAtual().orElseThrow(), acesso.terminalAtual());
    }
}
