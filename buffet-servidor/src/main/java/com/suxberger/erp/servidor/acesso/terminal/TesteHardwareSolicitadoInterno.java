package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.hardware.TipoTesteHardware;
import java.util.UUID;

/** Evento interno: teste gravado; o terminal é avisado depois do commit. */
record TesteHardwareSolicitadoInterno(UUID testeId, UUID terminalId, TipoTesteHardware tipo) {}
