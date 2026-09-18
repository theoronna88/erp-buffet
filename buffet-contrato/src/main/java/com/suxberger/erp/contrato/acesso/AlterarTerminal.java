package com.suxberger.erp.contrato.acesso;

import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code PUT /api/v1/terminais/{id}/configuracao}: nome, tela inicial e hardware. */
public record AlterarTerminal(
        @NotBlank @Size(max = 60) String nome,
        @NotNull TelaInicial telaInicial,
        @NotNull @Valid ConfiguracaoHardware configuracao) {}
