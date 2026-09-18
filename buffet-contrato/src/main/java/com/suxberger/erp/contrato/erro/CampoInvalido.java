package com.suxberger.erp.contrato.erro;

/** Um campo da requisição que não passou na validação. */
public record CampoInvalido(String campo, String mensagem) {}
