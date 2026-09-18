package com.suxberger.erp.servidor.acesso.operador;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OperadorRepository extends JpaRepository<Operador, UUID> {

    List<Operador> findAllByOrderByNomeAsc();

    List<Operador> findAllByAtivoTrue();
}
