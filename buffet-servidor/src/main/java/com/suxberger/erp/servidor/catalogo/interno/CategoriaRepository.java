package com.suxberger.erp.servidor.catalogo.interno;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CategoriaRepository extends JpaRepository<Categoria, UUID> {

    List<Categoria> findAllByOrderByOrdemAscNomeAsc();

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, UUID id);
}
