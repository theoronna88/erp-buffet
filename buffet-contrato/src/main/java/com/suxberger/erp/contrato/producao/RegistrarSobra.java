package com.suxberger.erp.contrato.producao;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** O que voltou de uma cuba ao fim do serviço. */
public record RegistrarSobra(
        @NotNull LocalDate data,
        @NotNull UUID preparacaoId,
        @NotBlank @Size(max = 20) String cuba,

        @NotNull @DecimalMin("0.001") @Digits(integer = 6, fraction = 3)
        BigDecimal kg,

        @NotNull DestinoSobra destino) {}
