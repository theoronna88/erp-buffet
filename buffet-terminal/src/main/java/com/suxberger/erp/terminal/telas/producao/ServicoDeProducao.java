package com.suxberger.erp.terminal.telas.producao;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Produção (bloqueante: fora da thread do JavaFX). */
public interface ServicoDeProducao {

    List<Preparacao> preparacoes();

    Preparacao salvarPreparacao(Optional<UUID> id, SalvarPreparacao dados);

    List<Insumo> insumos();
}
