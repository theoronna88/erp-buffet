package com.suxberger.erp.servidor.financeiro.interno;

import java.math.BigDecimal;
import java.util.UUID;

/** Evento interno: um caixa não bateu; quem pode aprovar é avisado depois do commit. */
record CaixaAguardandoAprovacaoInterno(UUID sessaoId, UUID terminalId, BigDecimal diferencaTotal) {}
