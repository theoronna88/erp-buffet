package com.suxberger.erp.servidor.acesso.impressora;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImpressoraRepository extends JpaRepository<Impressora, UUID> {

    List<Impressora> findAllByOrderByNomeAsc();

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, UUID id);
}
