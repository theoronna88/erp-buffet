package com.suxberger.erp.contrato.financeiro;

import com.suxberger.erp.contrato.vendas.FormaPagamento;
import java.math.BigDecimal;

/** @param esperado em dinheiro: fundo + vendas + suprimentos − sangrias; nas outras formas: vendas */
public record ResumoPorForma(
        FormaPagamento forma, BigDecimal vendas, BigDecimal suprimentos, BigDecimal sangrias, BigDecimal esperado) {}
