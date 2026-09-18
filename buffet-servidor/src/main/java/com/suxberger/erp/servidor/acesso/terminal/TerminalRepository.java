package com.suxberger.erp.servidor.acesso.terminal;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TerminalRepository extends JpaRepository<Terminal, UUID> {

    List<Terminal> findAllByOrderByNomeAsc();

    boolean existsByAtivoTrue();

    long countByAtivoTrue();

    /**
     * Registra o contato sem passar pela versão da entidade: requisições simultâneas do mesmo terminal não podem
     * disputar o bloqueio otimista só por isso. Só grava se o último registro for anterior a {@code limite}.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE Terminal t SET t.ultimoContatoEm = :agora
             WHERE t.id = :id AND (t.ultimoContatoEm IS NULL OR t.ultimoContatoEm < :limite)
            """)
    int registrarContato(UUID id, Instant agora, Instant limite);
}
