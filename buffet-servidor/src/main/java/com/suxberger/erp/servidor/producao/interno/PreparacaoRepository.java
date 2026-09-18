package com.suxberger.erp.servidor.producao.interno;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface PreparacaoRepository extends JpaRepository<Preparacao, UUID> {

    List<Preparacao> findAllByOrderByNomeAsc();

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, UUID id);
}
