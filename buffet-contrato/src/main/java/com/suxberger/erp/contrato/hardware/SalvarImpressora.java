package com.suxberger.erp.contrato.hardware;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Criação e alteração de impressora. Os campos exigidos dependem do tipo (ver {@link Impressora}). */
public record SalvarImpressora(
        @NotBlank @Size(max = 60) String nome,
        @NotNull TipoImpressora tipo,
        boolean ativa,
        String ip,
        @Min(1) @Max(65535) Integer porta,
        UUID terminalId,
        String portaSerial,
        Integer baud,
        @Min(16) @Max(80) int colunas,
        boolean cortarPapel,
        boolean temGaveta) {}
