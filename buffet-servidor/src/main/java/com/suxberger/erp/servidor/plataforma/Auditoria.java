package com.suxberger.erp.servidor.plataforma;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Registra ações na trilha de auditoria (seção 9.7 do plano), na transação de quem chama: se a ação for desfeita,
 * o registro também é. Terminal e operador vêm da {@link FonteDeAutoria}.
 */
public interface Auditoria {

    /**
     * @param acao o que foi feito, em maiúsculas (ex.: {@code CANCELAR_ITEM})
     * @param entidade tipo do objeto afetado (ex.: {@code Comanda})
     * @param entidadeId id do objeto afetado
     * @param autorizadorId operador que autorizou com o próprio PIN, quando a ação exige autorização
     * @param detalhes dados complementares, gravados em JSON
     */
    void registrar(
            String acao,
            String entidade,
            Optional<UUID> entidadeId,
            Optional<UUID> autorizadorId,
            Map<String, ?> detalhes);

    default void registrar(String acao, String entidade, UUID entidadeId, Map<String, ?> detalhes) {
        registrar(acao, entidade, Optional.of(entidadeId), Optional.empty(), detalhes);
    }
}
