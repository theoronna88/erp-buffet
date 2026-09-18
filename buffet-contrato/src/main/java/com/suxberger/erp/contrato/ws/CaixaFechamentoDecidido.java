package com.suxberger.erp.contrato.ws;

import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import java.util.UUID;

/** Dados de {@code CAIXA_FECHAMENTO_DECIDIDO}: o gerente aprovou ou corrigiu, de qualquer terminal. */
public record CaixaFechamentoDecidido(UUID sessaoId, UUID terminalId, DecisaoFechamentoCaixa decisao) {}
