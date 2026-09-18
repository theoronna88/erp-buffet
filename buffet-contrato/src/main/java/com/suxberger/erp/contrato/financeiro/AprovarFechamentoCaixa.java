package com.suxberger.erp.contrato.financeiro;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Decisão do gerente sobre o fechamento que não bateu.
 *
 * @param parecer justificativa (aprovação) ou parecer do que foi feito (correção); sempre obrigatório
 * @param contadoCorrigido obrigatório em {@code CORRIGIDO}: a contagem certa por forma
 */
public record AprovarFechamentoCaixa(
        @NotNull DecisaoFechamentoCaixa decisao,
        @NotBlank @Size(max = 1000) String parecer,
        List<@Valid ValorPorForma> contadoCorrigido) {}
