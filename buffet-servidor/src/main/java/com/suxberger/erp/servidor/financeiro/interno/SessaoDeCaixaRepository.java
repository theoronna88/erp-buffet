package com.suxberger.erp.servidor.financeiro.interno;

import com.suxberger.erp.contrato.financeiro.StatusSessaoCaixa;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface SessaoDeCaixaRepository extends JpaRepository<SessaoDeCaixa, UUID> {

    Optional<SessaoDeCaixa> findByTerminalIdAndStatus(UUID terminalId, StatusSessaoCaixa status);

    Optional<SessaoDeCaixa> findFirstByTerminalIdAndStatusIn(
            UUID terminalId, java.util.Collection<StatusSessaoCaixa> status);

    java.util.List<SessaoDeCaixa> findByStatusOrderByFechadaEmAsc(StatusSessaoCaixa status);

    long countByStatus(StatusSessaoCaixa status);
}
