package com.suxberger.erp.contrato.acesso;

import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.HardwareDetectado;
import java.time.Instant;
import java.util.UUID;

/** Terminal registrado, como a gerência o vê na lista de terminais. */
public record Terminal(
        UUID id,
        String nome,
        boolean ativo,
        Instant ultimoContatoEm,
        String versaoApp,
        TelaInicial telaInicial,
        ConfiguracaoHardware configuracao,
        HardwareDetectado hardwareDetectado) {}
