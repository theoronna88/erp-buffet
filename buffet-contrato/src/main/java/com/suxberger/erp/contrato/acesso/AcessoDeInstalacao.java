package com.suxberger.erp.contrato.acesso;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Senha de instalação do restaurante, definida pelo técnico ao instalar o servidor. */
public record AcessoDeInstalacao(@NotBlank @Size(max = 200) String senhaInstalacao) {}
