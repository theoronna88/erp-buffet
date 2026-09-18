package com.suxberger.erp.servidor.estoque.interno;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface InsumoRepository extends JpaRepository<Insumo, UUID> {

    List<Insumo> findAllByOrderByNomeAsc();

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, UUID id);

    /** Para alterar saldo e custo: bloqueia a linha até o fim da transação (entradas e baixas simultâneas). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Insumo i WHERE i.id = :id")
    Optional<Insumo> paraMovimentar(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Insumo i WHERE i.id IN :ids ORDER BY i.id")
    List<Insumo> paraMovimentar(Collection<UUID> ids);
}
