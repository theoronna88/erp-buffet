package com.suxberger.erp.servidor.acesso.terminal;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TerminalRepository extends JpaRepository<Terminal, UUID> {

    List<Terminal> findAllByOrderByNomeAsc();

    boolean existsByAtivoTrue();
}
