package com.suxberger.erp.terminal.telas.caixa;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.financeiro.AbrirSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.AprovarFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.FecharSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.MovimentoAvulso;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ValorPorForma;
import com.suxberger.erp.contrato.vendas.AplicarDesconto;
import com.suxberger.erp.contrato.vendas.Cancelamento;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ComandaResumo;
import com.suxberger.erp.contrato.vendas.FecharComanda;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.LancarItem;
import com.suxberger.erp.contrato.vendas.RegistrarPagamento;
import com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal;
import com.suxberger.erp.terminal.api.ClienteApi;
import com.suxberger.erp.terminal.api.ErroApiException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.type.TypeReference;

public class ServicoDeCaixaHttp implements ServicoDeCaixa {

    private final ClienteApi api;

    public ServicoDeCaixaHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public Optional<SessaoCaixa> sessaoAtual() {
        try {
            return Optional.of(api.get("/api/v1/caixa/sessoes/atual", SessaoCaixa.class));
        } catch (ErroApiException e) {
            if (CodigoErro.CAIXA_FECHADO.name().equals(e.codigo())) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public SessaoCaixa abrirCaixa(BigDecimal fundoTroco) {
        return api.post("/api/v1/caixa/sessoes", new AbrirSessaoCaixa(fundoTroco), SessaoCaixa.class);
    }

    @Override
    public SessaoCaixa sangria(UUID sessao, BigDecimal valor, String motivo, Optional<String> autorizador, UUID chave) {
        return api.post(
                "/api/v1/caixa/sessoes/" + sessao + "/sangrias",
                new MovimentoAvulso(valor, motivo),
                SessaoCaixa.class,
                Optional.of(chave),
                comAutorizador(autorizador));
    }

    @Override
    public SessaoCaixa suprimento(UUID sessao, BigDecimal valor, String motivo, UUID chave) {
        return api.post(
                "/api/v1/caixa/sessoes/" + sessao + "/suprimentos",
                new MovimentoAvulso(valor, motivo),
                SessaoCaixa.class,
                chave);
    }

    @Override
    public ConferenciaCaixa conferirCaixa(UUID sessao, List<ValorPorForma> contado) {
        return api.post(
                "/api/v1/caixa/sessoes/" + sessao + "/conferencia",
                new FecharSessaoCaixa(contado, null),
                ConferenciaCaixa.class);
    }

    @Override
    public ConferenciaCaixa fecharCaixa(
            UUID sessao, List<ValorPorForma> contado, Optional<String> justificativa, UUID chave) {
        return api.post(
                "/api/v1/caixa/sessoes/" + sessao + "/fechamento",
                new FecharSessaoCaixa(contado, justificativa.orElse(null)),
                ConferenciaCaixa.class,
                chave);
    }

    @Override
    public ConferenciaCaixa aprovarFechamento(
            UUID sessao,
            DecisaoFechamentoCaixa decisao,
            String parecer,
            List<ValorPorForma> contadoCorrigido,
            Optional<String> autorizador) {
        return api.post(
                "/api/v1/caixa/sessoes/" + sessao + "/aprovacao",
                new AprovarFechamentoCaixa(decisao, parecer, contadoCorrigido),
                ConferenciaCaixa.class,
                Optional.empty(),
                comAutorizador(autorizador));
    }

    @Override
    public ConferenciaCaixa conferencia(UUID sessao) {
        return api.get("/api/v1/caixa/sessoes/" + sessao + "/conferencia", ConferenciaCaixa.class);
    }

    @Override
    public List<ComandaResumo> abertas() {
        return api.get("/api/v1/comandas/abertas", new TypeReference<List<ComandaResumo>>() {});
    }

    @Override
    public Optional<Comanda> abertaComNumero(int numero) {
        try {
            return Optional.of(api.get("/api/v1/comandas/por-numero/" + numero, Comanda.class));
        } catch (ErroApiException e) {
            if (CodigoErro.COMANDA_NAO_ENCONTRADA.name().equals(e.codigo())) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public Comanda lancarItem(int numero, UUID produto, int quantidade, UUID chave) {
        return api.post(
                "/api/v1/comandas/por-numero/" + numero + "/itens",
                new LancarItem(produto, quantidade),
                Comanda.class,
                chave);
    }

    @Override
    public Comanda pagar(UUID comanda, FormaPagamento forma, BigDecimal valor, UUID chave) {
        return api.post(
                "/api/v1/comandas/" + comanda + "/pagamentos",
                new RegistrarPagamento(forma, valor),
                Comanda.class,
                chave);
    }

    @Override
    public Comanda removerPagamento(UUID comanda, UUID pagamento) {
        return api.delete("/api/v1/comandas/" + comanda + "/pagamentos/" + pagamento, Comanda.class);
    }

    @Override
    public Comanda desconto(UUID comanda, BigDecimal valor, String motivo, Optional<String> autorizador) {
        return api.post(
                "/api/v1/comandas/" + comanda + "/desconto",
                new AplicarDesconto(valor, motivo),
                Comanda.class,
                Optional.empty(),
                comAutorizador(autorizador));
    }

    @Override
    public Comanda cancelarItem(UUID comanda, UUID item, String motivo, Optional<String> autorizador) {
        return api.post(
                "/api/v1/comandas/" + comanda + "/itens/" + item + "/cancelamento",
                new Cancelamento(motivo),
                Comanda.class,
                Optional.empty(),
                comAutorizador(autorizador));
    }

    @Override
    public Comanda cancelarComanda(UUID comanda, String motivo, Optional<String> autorizador) {
        return api.post(
                "/api/v1/comandas/" + comanda + "/cancelamento",
                new Cancelamento(motivo),
                Comanda.class,
                Optional.empty(),
                comAutorizador(autorizador));
    }

    @Override
    public List<ComandaResumo> fechadasNestaSessao() {
        return api.get("/api/v1/comandas/fechadas-nesta-sessao", new TypeReference<List<ComandaResumo>>() {});
    }

    @Override
    public Comanda reabrir(UUID comanda, String motivo, Optional<String> autorizador, UUID chave) {
        return api.post(
                "/api/v1/comandas/" + comanda + "/reabertura",
                new Cancelamento(motivo),
                Comanda.class,
                Optional.of(chave),
                comAutorizador(autorizador));
    }

    @Override
    public Comanda fechar(UUID comanda, Optional<String> documento, TipoDocumentoFiscal tipo, UUID chave) {
        return api.post(
                "/api/v1/comandas/" + comanda + "/fechamento",
                new FecharComanda(documento.orElse(null), tipo),
                Comanda.class,
                chave);
    }

    @Override
    public List<Produto> produtosAtivos() {
        return api.get("/api/v1/produtos?ativos=true", new TypeReference<List<Produto>>() {});
    }

    private static Map<String, String> comAutorizador(Optional<String> autorizador) {
        return autorizador.map(pin -> Map.of(Cabecalhos.AUTORIZADOR_PIN, pin)).orElse(Map.of());
    }
}
