package com.suxberger.erp.servidor.vendas.infra.persistencia;

import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.servidor.vendas.dominio.Comanda;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ComandaJpa extends JpaRepository<Comanda, UUID> {

    Optional<Comanda> findByNumeroAndStatus(int numero, StatusComanda status);

    List<Comanda> findByStatusOrderByNumeroAsc(StatusComanda status);

    List<Comanda> findDistinctByStatusAndPagamentos_SessaoCaixaId(StatusComanda status, UUID sessaoCaixaId);

    List<Comanda> findBySessaoCaixaFechamentoIdAndStatusOrderByFechadaEmDesc(UUID sessaoCaixa, StatusComanda status);
}
