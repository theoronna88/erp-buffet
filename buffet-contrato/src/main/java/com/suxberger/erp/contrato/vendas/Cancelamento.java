package com.suxberger.erp.contrato.vendas;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cancelamento de item ou de comanda: o motivo é obrigatório e fica registrado. */
public record Cancelamento(@NotBlank @Size(max = 200) String motivo) {}
