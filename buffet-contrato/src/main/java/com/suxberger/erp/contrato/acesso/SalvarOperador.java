package com.suxberger.erp.contrato.acesso;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

/**
 * Criação e alteração de operador.
 *
 * @param pin obrigatório na criação; na alteração, {@code null} mantém o PIN atual
 */
public record SalvarOperador(
        @NotBlank @Size(max = 80) String nome,

        @Pattern(regexp = "\\d{4,6}", message = "PIN deve ter de 4 a 6 dígitos")
        String pin,

        boolean ativo,
        @NotNull Set<UUID> papeis) {}
