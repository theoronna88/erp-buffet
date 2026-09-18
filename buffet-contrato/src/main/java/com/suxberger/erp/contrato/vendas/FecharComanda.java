package com.suxberger.erp.contrato.vendas;

import jakarta.validation.constraints.Size;

/**
 * @param documentoConsumidor CPF ou CNPJ "na nota", opcional
 * @param tipoDocumentoFiscal cupom (padrão) ou nota grande; sem efeito até a fase fiscal
 */
public record FecharComanda(@Size(max = 20) String documentoConsumidor, TipoDocumentoFiscal tipoDocumentoFiscal) {}
