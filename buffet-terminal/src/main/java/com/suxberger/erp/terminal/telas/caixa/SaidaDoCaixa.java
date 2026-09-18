package com.suxberger.erp.terminal.telas.caixa;

import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.vendas.Comanda;

/**
 * Impressões e gaveta do caixa, nos dispositivos configurados para o terminal. Chamadas bloqueantes (fora da thread
 * da interface); falha vira {@code RuntimeException} com mensagem ao operador. Sem dispositivo configurado, não faz
 * nada e devolve {@code false}.
 */
public interface SaidaDoCaixa {

    boolean comprovante(Comanda comanda, String operador);

    boolean conferencia(Comanda comanda);

    boolean abrirGaveta();

    boolean relatorioDeCaixa(ConferenciaCaixa conferencia, String operador);
}
