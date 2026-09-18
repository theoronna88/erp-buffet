package com.suxberger.erp.servidor.financeiro.interno;

import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import java.util.UUID;

/** Evento interno: o gerente decidiu o fechamento; o terminal do caixa é avisado depois do commit. */
record CaixaFechamentoDecididoInterno(UUID sessaoId, UUID terminalId, DecisaoFechamentoCaixa decisao) {}
