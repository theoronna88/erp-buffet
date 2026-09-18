package com.suxberger.erp.contrato.ws;

import com.suxberger.erp.contrato.hardware.TipoTesteHardware;
import java.util.UUID;

/** Dados de {@code TESTE_HARDWARE_SOLICITADO}: o terminal executa e devolve por REST. */
public record TesteHardwareSolicitado(UUID testeId, TipoTesteHardware tipo) {}
