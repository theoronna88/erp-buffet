package com.suxberger.erp.terminal.telas.caixa;

import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.Pagamento;
import com.suxberger.erp.contrato.vendas.StatusComanda;
import java.math.BigDecimal;
import java.util.List;

/** Comanda de exemplo para testes de outros pacotes. */
public final class CaixaViewModelTestDados {

    private CaixaViewModelTestDados() {}

    public static Comanda comanda(List<Pagamento> pagamentos) {
        return CaixaViewModelTest.comanda(pagamentos, BigDecimal.ZERO, StatusComanda.FECHADA);
    }
}
