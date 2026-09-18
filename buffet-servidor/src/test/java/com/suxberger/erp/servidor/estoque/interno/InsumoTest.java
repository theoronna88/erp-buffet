package com.suxberger.erp.servidor.estoque.interno;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.estoque.SalvarInsumo;
import com.suxberger.erp.contrato.estoque.Unidade;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Custo médio ponderado, baixa e inventário do insumo, sem Spring. */
class InsumoTest {

    private final Insumo arroz = new Insumo(new SalvarInsumo("Arroz", Unidade.KG, new BigDecimal("5"), true));

    @Test
    void primeiraEntradaDefineOCustoESegundaPondera() {
        arroz.entrada(new BigDecimal("10"), new BigDecimal("50.00"));
        assertThat(arroz.getCustoMedio()).isEqualByComparingTo("5.0000");

        arroz.entrada(new BigDecimal("5"), new BigDecimal("40.00"));

        assertThat(arroz.getSaldo()).isEqualByComparingTo("15.000");
        assertThat(arroz.getCustoMedio()).isEqualByComparingTo("6.0000");
    }

    @Test
    void baixaAoCustoMedioPodeDeixarSaldoNegativo() {
        arroz.entrada(new BigDecimal("2"), new BigDecimal("12.00"));

        BigDecimal valor = arroz.baixar(new BigDecimal("3.5"));

        assertThat(valor).isEqualByComparingTo("21.00");
        assertThat(arroz.getSaldo()).isEqualByComparingTo("-1.500");
        assertThat(arroz.paraDto().abaixoDoMinimo()).isTrue();
        assertThat(arroz.paraDto().valorEmEstoque()).isEqualByComparingTo("0");
    }

    @Test
    void entradaComSaldoNegativoAssumeOCustoDaEntrada() {
        arroz.entrada(new BigDecimal("1"), new BigDecimal("6.00"));
        arroz.baixar(new BigDecimal("3"));

        arroz.entrada(new BigDecimal("10"), new BigDecimal("80.00"));

        assertThat(arroz.getSaldo()).isEqualByComparingTo("8.000");
        assertThat(arroz.getCustoMedio()).isEqualByComparingTo("8.0000");
    }

    @Test
    void inventarioDevolveADiferenca() {
        arroz.entrada(new BigDecimal("10"), new BigDecimal("50.00"));

        BigDecimal diferenca = arroz.ajustar(new BigDecimal("9.250"));

        assertThat(diferenca).isEqualByComparingTo("-0.750");
        assertThat(arroz.valorDe(diferenca)).isEqualByComparingTo("-3.75");
        assertThat(arroz.getSaldo()).isEqualByComparingTo("9.250");
        assertThat(arroz.getCustoMedio()).as("inventário não muda o custo").isEqualByComparingTo("5.0000");
    }
}
