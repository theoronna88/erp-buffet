package com.suxberger.erp.terminal.telas.producao;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.producao.LancamentoProducao;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.ProducaoDoDia;
import com.suxberger.erp.contrato.producao.RegistrarProducao;
import com.suxberger.erp.contrato.producao.RegistrarSobra;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.contrato.producao.Sobra;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Produção (bloqueante: fora da thread do JavaFX). */
public interface ServicoDeProducao {

    List<Preparacao> preparacoes();

    Preparacao salvarPreparacao(Optional<UUID> id, SalvarPreparacao dados);

    List<Insumo> insumos();

    ProducaoDoDia dia(LocalDate data);

    LancamentoProducao produzir(RegistrarProducao pedido, UUID chave);

    LancamentoProducao cancelar(UUID lancamento, String motivo, Optional<String> autorizador);

    Sobra sobra(RegistrarSobra pedido, UUID chave);

    void excluirSobra(UUID sobra);
}
