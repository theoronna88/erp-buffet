package com.suxberger.erp.servidor.fiscal;

import java.util.UUID;

public record ResultadoCancelamento(UUID documentoFiscalId, StatusDocumentoFiscal status, String mensagem) {}
