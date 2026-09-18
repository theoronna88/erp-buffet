package com.suxberger.erp.servidor.plataforma;

import java.util.Optional;
import java.util.UUID;

/** Quem está agindo na requisição atual: o terminal e o operador logado, quando houver. */
public record Autoria(Optional<UUID> terminalId, Optional<UUID> operadorId) {

    public static final Autoria ANONIMA = new Autoria(Optional.empty(), Optional.empty());
}
