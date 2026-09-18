package com.suxberger.erp.contrato.acesso;

import java.util.UUID;

/** Resposta do pareamento: o terminal grava {@code terminalId} e {@code chave} no {@code terminal.properties}. */
public record CredenciaisTerminal(UUID terminalId, String chave, String nome) {}
