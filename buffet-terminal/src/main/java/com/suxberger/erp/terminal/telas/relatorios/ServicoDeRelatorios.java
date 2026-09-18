package com.suxberger.erp.terminal.telas.relatorios;

import com.suxberger.erp.contrato.relatorios.RelatorioDeProducao;
import com.suxberger.erp.contrato.relatorios.RelatorioDeVendas;
import java.time.LocalDate;

/** Relatórios (bloqueante: fora da thread do JavaFX). */
public interface ServicoDeRelatorios {

    RelatorioDeVendas vendas(LocalDate de, LocalDate ate);

    RelatorioDeProducao producao(LocalDate de, LocalDate ate);
}
