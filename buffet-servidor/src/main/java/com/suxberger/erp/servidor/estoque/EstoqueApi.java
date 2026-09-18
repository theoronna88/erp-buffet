package com.suxberger.erp.servidor.estoque;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** API do estoque para os outros módulos. */
public interface EstoqueApi {

    /** Insumos encontrados, por id (os inexistentes ficam de fora). */
    Map<UUID, InsumoParaFicha> insumos(Collection<UUID> ids);
}
