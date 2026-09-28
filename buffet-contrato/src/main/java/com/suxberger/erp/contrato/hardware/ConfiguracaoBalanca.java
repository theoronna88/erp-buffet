package com.suxberger.erp.contrato.hardware;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

/**
 * Balança do terminal.
 *
 * @param porta porta serial ({@code COM3}); só para {@code TOLEDO_PRT1} e {@code URANO}
 * @param pesosSimuladosGramas só para {@code SIMULADA}: pesos sorteados a cada prato
 * @param semente só para {@code SIMULADA}: {@code null} sorteia de verdade; um número repete a mesma sequência
 * @param chanceErro só para {@code SIMULADA}: probabilidade (0 a 1) de uma leitura de erro
 */
public record ConfiguracaoBalanca(
        @NotNull TipoBalanca tipo,
        String porta,
        @Positive int baud,
        @Min(1) int pesoMinimoGramas,
        @Min(1) @Max(20) int leiturasEstaveis,
        boolean lancamentoAutomatico,
        @NotNull List<@Positive Integer> pesosSimuladosGramas,
        Long semente,
        @Min(50) int intervaloLeituraMs,
        @Min(0) @Max(1) double chanceErro) {

    public static final List<Integer> PESOS_PADRAO = List.of(180, 245, 320, 410, 520, 615, 740, 880, 1050);

    public static ConfiguracaoBalanca nenhuma() {
        return new ConfiguracaoBalanca(TipoBalanca.NENHUMA, null, 9600, 20, 3, true, PESOS_PADRAO, null, 200, 0);
    }

    public static ConfiguracaoBalanca simulada() {
        return new ConfiguracaoBalanca(TipoBalanca.SIMULADA, null, 9600, 20, 3, true, PESOS_PADRAO, null, 200, 0);
    }
}
