package com.suxberger.erp.servidor.acesso.papel;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PapelRepository extends JpaRepository<Papel, UUID> {

    List<Papel> findAllByOrderByNomeAsc();

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, UUID id);

    @Query(value = "SELECT count(*) > 0 FROM acesso_operador_papel WHERE papel_id = :papelId", nativeQuery = true)
    boolean estaEmUso(UUID papelId);
}
