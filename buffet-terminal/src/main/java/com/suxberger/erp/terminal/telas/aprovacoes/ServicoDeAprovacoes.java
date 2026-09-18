package com.suxberger.erp.terminal.telas.aprovacoes;

import com.suxberger.erp.contrato.financeiro.AprovarFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.FechamentoAguardando;
import java.util.List;
import java.util.UUID;

/** Fechamentos de caixa que esperam o gerente (bloqueante: fora da thread do JavaFX). */
public interface ServicoDeAprovacoes {

    List<FechamentoAguardando> aguardando();

    ConferenciaCaixa decidir(UUID sessao, AprovarFechamentoCaixa decisao);
}
