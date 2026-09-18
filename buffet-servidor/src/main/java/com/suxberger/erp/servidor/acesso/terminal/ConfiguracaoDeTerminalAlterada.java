package com.suxberger.erp.servidor.acesso.terminal;

import java.util.UUID;

/** Evento interno: a configuração do terminal mudou; ele recebe CONFIG_TERMINAL_ALTERADA depois do commit. */
public record ConfiguracaoDeTerminalAlterada(UUID terminalId) {}
