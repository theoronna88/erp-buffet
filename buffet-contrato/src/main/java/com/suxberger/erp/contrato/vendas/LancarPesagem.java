package com.suxberger.erp.contrato.vendas;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Pesagem lida da balança: o valor é calculado pelo servidor, nunca enviado pelo terminal. */
public record LancarPesagem(@NotNull UUID produtoId, @Min(1) int pesoGramas) {}
