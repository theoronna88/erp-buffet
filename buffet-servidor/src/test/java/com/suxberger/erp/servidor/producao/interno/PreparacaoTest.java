package com.suxberger.erp.servidor.producao.interno;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Ficha técnica: custo por kg e consumo proporcional, sem Spring. */
class PreparacaoTest {

    private static final UUID ARROZ = UUID.randomUUID();
    private static final UUID OLEO = UUID.randomUUID();
    private static final UUID SAL = UUID.randomUUID();

    /** Arroz branco: 1 kg de arroz, 0,05 L de óleo e 0,02 kg de sal rendem 2,5 kg. */
    private final Preparacao arrozBranco = new Preparacao(new SalvarPreparacao(
            "Arroz branco",
            new BigDecimal("2.5"),
            true,
            List.of(item(ARROZ, "1"), item(OLEO, "0.05"), item(SAL, "0.02"))));

    private final Map<UUID, BigDecimal> custos =
            Map.of(ARROZ, new BigDecimal("6.00"), OLEO, new BigDecimal("8.00"), SAL, new BigDecimal("2.00"));

    @Test
    void custoDaReceitaEPorKg() {
        // 1 × 6,00 + 0,05 × 8,00 + 0,02 × 2,00 = 6,44; ÷ 2,5 kg = 2,576
        assertThat(arrozBranco.custoReceita(custos)).isEqualByComparingTo("6.44");
        assertThat(arrozBranco.custoPorKg(custos)).isEqualByComparingTo("2.5760");
    }

    @Test
    void consumoProporcionalAoProduzido() {
        assertThat(arrozBranco.consumoPara(new BigDecimal("5")))
                .containsExactly(
                        Map.entry(ARROZ, new BigDecimal("2.000")),
                        Map.entry(OLEO, new BigDecimal("0.100")),
                        Map.entry(SAL, new BigDecimal("0.040")));
        assertThat(arrozBranco.consumoPara(new BigDecimal("3.3")).get(OLEO)).isEqualByComparingTo("0.066");
    }

    @Test
    void insumoSemCustoAindaNaoPesa() {
        assertThat(arrozBranco.custoPorKg(Map.of(ARROZ, new BigDecimal("6.00"))))
                .isEqualByComparingTo("2.4000");
    }

    @Test
    void fichaSemInsumoOuComInsumoRepetidoEhRecusada() {
        assertThatThrownBy(() -> new Preparacao(new SalvarPreparacao("Vazia", BigDecimal.ONE, true, List.of())))
                .isInstanceOfSatisfying(
                        ErroNegocioException.class,
                        e -> assertThat(e.codigo()).isEqualTo(CodigoErro.FICHA_TECNICA_INVALIDA));
        assertThatThrownBy(() -> new Preparacao(new SalvarPreparacao(
                        "Repetida", BigDecimal.ONE, true, List.of(item(ARROZ, "1"), item(ARROZ, "2")))))
                .hasMessageContaining("duas vezes");
    }

    private static SalvarPreparacao.Item item(UUID insumo, String quantidade) {
        return new SalvarPreparacao.Item(insumo, new BigDecimal(quantidade));
    }
}
