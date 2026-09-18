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

    @Test
    void comprovanteDeFechamentoTemItensPagamentosTrocoEOperador() {
        var pagamentos = java.util.List.of(
                new com.suxberger.erp.contrato.vendas.Pagamento(
                        java.util.UUID.randomUUID(),
                        com.suxberger.erp.contrato.vendas.FormaPagamento.PIX,
                        new java.math.BigDecimal("20.00"),
                        null,
                        java.math.BigDecimal.ZERO,
                        java.time.Instant.now()),
                new com.suxberger.erp.contrato.vendas.Pagamento(
                        java.util.UUID.randomUUID(),
                        com.suxberger.erp.contrato.vendas.FormaPagamento.DINHEIRO,
                        new java.math.BigDecimal("24.85"),
                        new java.math.BigDecimal("50.00"),
                        new java.math.BigDecimal("25.15"),
                        java.time.Instant.now()));
        var comanda = com.suxberger.erp.terminal.telas.caixa.CaixaViewModelTestDados.comanda(pagamentos);

        String texto = RenderizadorTexto.renderizar(Layouts.comprovanteDeFechamento(comanda, "Carla", "Caixa"), 48);

        assertThat(texto)
                .contains("NÃO É DOCUMENTO FISCAL")
                .contains("COMANDA 42")
                .contains("Buffet")
                .contains("0,520 kg")
                .contains("Pix")
                .contains("R$ 50,00")
                .contains("Troco")
                .contains("R$ 25,15")
                .contains("Operador: Carla");
    }

    @Test
    void relatorioDeCaixaMostraEsperadoContadoEDiferenca() {
        var conferencia = new com.suxberger.erp.contrato.financeiro.ConferenciaCaixa(
                java.util.UUID.randomUUID(),
                com.suxberger.erp.contrato.financeiro.StatusSessaoCaixa.FECHADA,
                java.time.Instant.now(),
                java.time.Instant.now(),
                new java.math.BigDecimal("100.00"),
                3,
                java.util.List.of(new com.suxberger.erp.contrato.financeiro.ConferenciaCaixa.Linha(
                        com.suxberger.erp.contrato.vendas.FormaPagamento.DINHEIRO,
                        new java.math.BigDecimal("144.85"),
                        new java.math.BigDecimal("140.00"),
                        new java.math.BigDecimal("-4.85"),
                        new java.math.BigDecimal("150.00"))),
                true,
                new java.math.BigDecimal("-4.85"),
                "Troco dado a mais",
                com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa.CORRIGIDO,
                "Recontei a gaveta");

        String texto = RenderizadorTexto.renderizar(Layouts.relatorioDeCaixa(conferencia, "Carla", "Caixa"), 48);

        assertThat(texto)
                .contains("FECHAMENTO DE CAIXA")
                .contains("Dinheiro")
                .contains("R$ 144,85")
                .contains("R$ 140,00")
                .contains("DIFERENÇA TOTAL")
                .contains("NÃO BATEU")
                .contains("Contado pelo operador")
                .contains("Troco dado a mais")
                .contains("CORRIGIDO PELO GERENTE")
                .contains("Recontei a gaveta");
    }
}
