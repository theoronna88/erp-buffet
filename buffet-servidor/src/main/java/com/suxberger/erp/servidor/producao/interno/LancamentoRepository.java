package com.suxberger.erp.servidor.producao.interno;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface LancamentoRepository extends JpaRepository<LancamentoDeProducao, UUID> {

    List<LancamentoDeProducao> findByDataOrderByRegistradoEmAsc(LocalDate data);
}
