package com.suxberger.erp.contrato.acesso;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record SalvarPapel(
        @NotBlank @Size(max = 60) String nome, @NotNull Set<Permissao> permissoes) {}
