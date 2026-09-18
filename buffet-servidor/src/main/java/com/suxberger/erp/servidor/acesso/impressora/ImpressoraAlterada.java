package com.suxberger.erp.servidor.acesso.impressora;

import java.util.UUID;

/** Evento interno: impressora alterada; os terminais que a usam recebem CONFIG_TERMINAL_ALTERADA. */
public record ImpressoraAlterada(UUID impressoraId) {}
