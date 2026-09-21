package com.suxberger.erp.servidor.vendas.aplicacao;

import com.suxberger.erp.servidor.vendas.ComandasAbertasApi;
import com.suxberger.erp.servidor.vendas.dominio.Comanda;
import com.suxberger.erp.servidor.vendas.dominio.ComandaRepositorio;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implementação da consulta de comandas abertas para o financeiro (bloqueio do fechamento do caixa). */
@Service
class ComandasAbertasService implements ComandasAbertasApi {

    private final ComandaRepositorio comandas;

    ComandasAbertasService(ComandaRepositorio comandas) {
        this.comandas = comandas;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> numerosComPagamentoNaSessao(UUID sessaoCaixaId) {
        return comandas.abertasComPagamentoNaSessao(sessaoCaixaId).stream()
                .map(Comanda::getNumero)
                .sorted()
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> numerosAbertas() {
        return comandas.abertas().stream().map(Comanda::getNumero).sorted().toList();
    }
}
