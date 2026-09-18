package com.suxberger.erp.contrato.ws;

import java.math.BigDecimal;
import java.util.UUID;

/** Dados de {@code CAIXA_AGUARDANDO_APROVACAO}: aviso para quem pode aprovar. */
public record CaixaAguardandoAprovacao(UUID sessaoId, UUID terminalId, BigDecimal diferencaTotal) {}
