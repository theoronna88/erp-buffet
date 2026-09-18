package com.suxberger.erp.servidor.estoque;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** API do estoque para os outros módulos. */
public interface EstoqueApi {

    /** Insumos encontrados, por id (os inexistentes ficam de fora). */
    Map<UUID, InsumoParaFicha> insumos(Collection<UUID> ids);

    /**
     * Baixa os insumos consumidos por um lançamento de produção, ao custo médio atual, na transação de quem chama.
     * Idempotente pela referência: repetir devolve o valor da baixa já feita.
     *
     * @param consumo quantidade por insumo, na unidade dele
     * @return o valor total baixado (o custo do lançamento)
     */
    BigDecimal baixarParaProducao(UUID referencia, Map<UUID, BigDecimal> consumo, String descricao);

    /** Devolve ao estoque, ao mesmo valor, a baixa da referência (lançamento cancelado). Idempotente. */
    void estornarProducao(UUID referencia, String descricao);
}
