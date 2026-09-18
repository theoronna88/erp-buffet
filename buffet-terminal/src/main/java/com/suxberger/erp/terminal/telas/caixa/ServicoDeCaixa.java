package com.suxberger.erp.terminal.telas.caixa;

import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ValorPorForma;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ComandaResumo;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Operações da tela de caixa. Bloqueantes: chame fora da thread do JavaFX. {@code autorizador}: PIN de um gerente
 * para ações restritas, quando o operador não tem a permissão.
 */
public interface ServicoDeCaixa {

    Optional<SessaoCaixa> sessaoAtual();

    SessaoCaixa abrirCaixa(BigDecimal fundoTroco);

    SessaoCaixa sangria(UUID sessao, BigDecimal valor, String motivo, Optional<String> autorizador, UUID chave);

    SessaoCaixa suprimento(UUID sessao, BigDecimal valor, String motivo, UUID chave);

    /** Confere a contagem sem fechar nada. */
    ConferenciaCaixa conferirCaixa(UUID sessao, List<ValorPorForma> contado);

    /** Fecha; se não bater, a justificativa é obrigatória e o fechamento aguarda a aprovação de um gerente. */
    ConferenciaCaixa fecharCaixa(UUID sessao, List<ValorPorForma> contado, Optional<String> justificativa, UUID chave);

    ConferenciaCaixa aprovarFechamento(
            UUID sessao,
            DecisaoFechamentoCaixa decisao,
            String parecer,
            List<ValorPorForma> contadoCorrigido,
            Optional<String> autorizador);

    /** Conferência da sessão (para imprimir o relatório quando o gerente decide em outro terminal). */
    ConferenciaCaixa conferencia(UUID sessao);

    List<ComandaResumo> abertas();

    Optional<Comanda> abertaComNumero(int numero);

    Comanda lancarItem(int numero, UUID produto, int quantidade, UUID chave);

    Comanda pagar(UUID comanda, FormaPagamento forma, BigDecimal valor, UUID chave);

    Comanda removerPagamento(UUID comanda, UUID pagamento);

    Comanda desconto(UUID comanda, BigDecimal valor, String motivo, Optional<String> autorizador);

    Comanda cancelarItem(UUID comanda, UUID item, String motivo, Optional<String> autorizador);

    Comanda cancelarComanda(UUID comanda, String motivo, Optional<String> autorizador);

    Comanda fechar(UUID comanda, Optional<String> documento, TipoDocumentoFiscal tipo, UUID chave);

    /** Comandas fechadas na sessão de caixa aberta deste terminal (as que podem ser reabertas). */
    List<ComandaResumo> fechadasNestaSessao();

    Comanda reabrir(UUID comanda, String motivo, Optional<String> autorizador, UUID chave);

    List<Produto> produtosAtivos();
}
