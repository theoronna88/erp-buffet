package com.suxberger.erp.servidor.acesso.terminal;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CodigoDePareamentoRepository extends JpaRepository<CodigoDePareamento, UUID> {

    Optional<CodigoDePareamento> findByCodigo(String codigo);
}
