package com.suxberger.erp.contrato.hardware;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Configuração de hardware de um terminal, guardada no servidor e editável de qualquer máquina (decisão D16).
 * Terminal recém-pareado nasce com {@link #padrao()}: nada configurado.
 */
public record ConfiguracaoHardware(
        @NotNull @Valid ConfiguracaoBalanca balanca,
        @NotNull ConfiguracaoImpressao impressao,
        @NotNull ConfiguracaoGaveta gaveta,
        @NotNull @Valid ConfiguracaoTela tela) {

    public static ConfiguracaoHardware padrao() {
        return new ConfiguracaoHardware(
                ConfiguracaoBalanca.nenhuma(),
                ConfiguracaoImpressao.nenhuma(),
                ConfiguracaoGaveta.nenhuma(),
                ConfiguracaoTela.padrao());
    }
}
