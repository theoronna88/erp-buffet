package com.suxberger.erp.servidor.producao.interno;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface SobraRepository extends JpaRepository<SobraDeCuba, UUID> {

    List<SobraDeCuba> findByDataOrderByRegistradoEmAsc(LocalDate data);

    List<SobraDeCuba> findByDataAndPreparacaoId(LocalDate data, UUID preparacaoId);
}
