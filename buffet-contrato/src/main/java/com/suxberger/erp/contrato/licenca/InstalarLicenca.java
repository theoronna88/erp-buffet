package com.suxberger.erp.contrato.licenca;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Conteúdo do arquivo de licença emitido pela empresa. */
public record InstalarLicenca(@NotBlank @Size(max = 4000) String conteudo) {}
