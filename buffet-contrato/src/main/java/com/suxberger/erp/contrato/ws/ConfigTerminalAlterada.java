package com.suxberger.erp.contrato.ws;

import java.util.UUID;

/** Dados de {@code CONFIG_TERMINAL_ALTERADA}: o terminal busca e reaplica a configuração sem reiniciar. */
public record ConfigTerminalAlterada(UUID terminalId) {}
