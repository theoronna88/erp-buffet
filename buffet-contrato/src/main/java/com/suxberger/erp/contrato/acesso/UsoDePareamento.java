package com.suxberger.erp.contrato.acesso;

import jakarta.validation.constraints.Size;

/** {@code POST /api/v1/pareamentos/{codigo}/uso}, enviado pelo terminal novo. */
public record UsoDePareamento(@Size(max = 40) String versaoApp) {}
