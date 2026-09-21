package com.suxberger.erp.servidor.vendas;

import java.util.List;
import java.util.UUID;

/**
 * Porta: consulta de comandas abertas, para o financeiro decidir se pode fechar a sessão de caixa. Implementada pelo
 * módulo {@code vendas}; usada pelo módulo {@code financeiro}, que depende de vendas (e não o contrário).
 *
 * <p>O caixa não pode fechar deixando dinheiro recebido fora da conferência (comanda com pagamento lançado nesta
 * sessão e ainda aberta), nem deixando uma comanda sem ninguém para cobrá-la (último caixa aberto do restaurante e
 * ainda há comanda aberta).
 */
public interface ComandasAbertasApi {

    /** Números, em ordem crescente, das comandas abertas com pagamento lançado nesta sessão de caixa. */
    List<Integer> numerosComPagamentoNaSessao(UUID sessaoCaixaId);

    /** Números, em ordem crescente, de todas as comandas abertas do restaurante. */
    List<Integer> numerosAbertas();
}
