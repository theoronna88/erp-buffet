package com.suxberger.erp.terminal.impressao;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.vendas.TipoItem;
import com.suxberger.erp.hardware.impressao.RenderizadorTexto;
import com.suxberger.erp.terminal.telas.balanca.BalancaViewModelTest;
import org.junit.jupiter.api.Test;

class LayoutsTest {

    @Test
    void ticketDePesagemTemComandaPesoPrecoValorEAvisoNaoFiscal() {
        var item = BalancaViewModelTest.item(TipoItem.PESADO, 520);
        var comanda = BalancaViewModelTest.comanda(42, item);

        String texto = RenderizadorTexto.renderizar(Layouts.ticketDePesagem(comanda, item, "Balança"), 48);

        assertThat(texto)
                .contains("NÃO É DOCUMENTO FISCAL")
                .contains("COMANDA 42")
                .contains("0,520 kg")
                .contains("R$ 69,90")
                .contains("R$ 36,35")
                .contains("Balança");
    }
}
