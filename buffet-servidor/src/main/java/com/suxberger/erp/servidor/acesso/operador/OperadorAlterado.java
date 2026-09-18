package com.suxberger.erp.servidor.acesso.operador;

import java.util.UUID;

/** Evento interno: operador alterado; as sessões dele são encerradas (as permissões podem ter mudado). */
public record OperadorAlterado(UUID operadorId) {}
