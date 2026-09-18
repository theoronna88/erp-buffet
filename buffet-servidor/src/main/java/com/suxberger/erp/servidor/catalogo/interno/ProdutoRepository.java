package com.suxberger.erp.servidor.catalogo.interno;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ProdutoRepository extends JpaRepository<Produto, UUID> {

    List<Produto> findAllByOrderByNomeAsc();

    List<Produto> findAllByAtivoTrueOrderByNomeAsc();

    boolean existsByCodigoBarrasAndIdNot(String codigoBarras, UUID id);
}
