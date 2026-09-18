package com.suxberger.erp.servidor.acesso.terminal;

import java.util.UUID;

/** Evento interno: terminal revogado ou com a máquina substituída; as sessões abertas nele são encerradas. */
public record TerminalRevogado(UUID terminalId) {}
