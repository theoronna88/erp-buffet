package com.suxberger.erp.servidor.vendas.infra.persistencia;

import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.servidor.vendas.dominio.Comanda;
import com.suxberger.erp.servidor.vendas.dominio.ComandaRepositorio;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class ComandaRepositorioJpa implements ComandaRepositorio {

    private final ComandaJpa jpa;

    ComandaRepositorioJpa(ComandaJpa jpa) {
        this.jpa = jpa;
    }

    @Override
    public Comanda salvar(Comanda comanda) {
        return jpa.save(comanda);
    }

    @Override
    public Optional<Comanda> porId(UUID id) {
        return jpa.findById(id);
    }

    @Override
    public Optional<Comanda> abertaComNumero(int numero) {
        return jpa.findByNumeroAndStatus(numero, StatusComanda.ABERTA);
    }

    @Override
    public List<Comanda> abertas() {
        return jpa.findByStatusOrderByNumeroAsc(StatusComanda.ABERTA);
    }

    @Override
    public List<Comanda> abertasComPagamentoNaSessao(UUID sessaoCaixa) {
        return jpa.findDistinctByStatusAndPagamentos_SessaoCaixaId(StatusComanda.ABERTA, sessaoCaixa);
    }

    @Override
    public List<Comanda> fechadasNaSessao(UUID sessaoCaixa) {
        return jpa.findBySessaoCaixaFechamentoIdAndStatusOrderByFechadaEmDesc(sessaoCaixa, StatusComanda.FECHADA);
    }

    @Override
    public void sincronizar() {
        jpa.flush();
    }
}
