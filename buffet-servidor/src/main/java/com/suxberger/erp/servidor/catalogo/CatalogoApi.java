package com.suxberger.erp.servidor.catalogo;

import java.util.Optional;
import java.util.UUID;

/** Consulta de produtos pelos outros módulos (vendas copia descrição e preço vigentes no lançamento). */
public interface CatalogoApi {

    Optional<ProdutoVigente> produto(UUID id);
}
