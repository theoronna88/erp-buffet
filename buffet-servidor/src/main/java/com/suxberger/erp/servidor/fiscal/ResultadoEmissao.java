package com.suxberger.erp.servidor.fiscal;

import java.util.UUID;

public record ResultadoEmissao(UUID documentoFiscalId, StatusDocumentoFiscal status, String mensagem) {}
