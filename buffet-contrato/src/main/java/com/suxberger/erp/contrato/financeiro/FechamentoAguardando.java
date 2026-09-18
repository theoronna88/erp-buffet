package com.suxberger.erp.contrato.financeiro;

/** Fechamento de caixa que não bateu, na lista do gerente: a sessão com a conferência e quem fechou onde. */
public record FechamentoAguardando(SessaoCaixa sessao, String terminal, String operador) {}
