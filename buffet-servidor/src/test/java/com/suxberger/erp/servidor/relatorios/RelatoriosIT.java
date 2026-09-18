package com.suxberger.erp.servidor.relatorios;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.BALANCA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.contrato.financeiro.AbrirSessaoCaixa;
import com.suxberger.erp.contrato.relatorios.RelatorioDeVendas;
import com.suxberger.erp.contrato.vendas.AplicarDesconto;
import com.suxberger.erp.contrato.vendas.Cancelamento;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.FecharComanda;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.LancarItem;
import com.suxberger.erp.contrato.vendas.LancarPesagem;
import com.suxberger.erp.contrato.vendas.RegistrarPagamento;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste.OperadorDeTeste;
import com.suxberger.erp.servidor.suporte.CatalogoDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

/** Relatório de vendas de um dia de teste, conferido com consultas diretas ao banco (aceite da Fase 4). */
@TesteDeIntegracao
class RelatoriosIT {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;
    private TerminalDeTeste balanca;
    private TerminalDeTeste caixa;
    private OperadorDeTeste operadorDoCaixa;
    private OperadorDeTeste gerente;
    private TerminalDeTeste gerencia;
    private Produto buffet;
    private Produto suco;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        balanca = acessos.logado(acessos.novoOperador(BALANCA));
        operadorDoCaixa = acessos.novoOperador(CAIXA);
        caixa = acessos.logado(operadorDoCaixa);
        gerente = acessos.novoOperador(GERENTE);
        gerencia = acessos.logado(gerente);
        CatalogoDeTeste catalogo = new CatalogoDeTeste(cliente, gerencia);
        buffet = catalogo.porQuilo("69.90");
        suco = catalogo.unitario("Suco", "8.50");
    }

    @Test
    void diaDeVendasConfereComOBanco() {
        LocalDate hoje = LocalDate.now(FUSO);
        RelatorioDeVendas antes = relatorio(hoje);
        cliente.post(
                "/api/v1/caixa/sessoes",
                json.writeValueAsString(new AbrirSessaoCaixa(BigDecimal.ZERO)),
                caixa.cabecalhos());

        // A: 520 g + suco = 44,85, desconto de 4,85 autorizado pelo gerente, Pix 40,00
        Comanda a = comanda(520, true);
        autorizado(
                "/api/v1/comandas/" + a.id() + "/desconto",
                new AplicarDesconto(new BigDecimal("4.85"), "Cliente frequente"));
        pagar(a, FormaPagamento.PIX, "40.00");
        fechar(a);
        // B: 300 g + suco, suco cancelado com autorização, dinheiro 50,00 (abate 20,97)
        Comanda b = comanda(300, true);
        UUID itemSuco = b.itens().getLast().id();
        autorizado(
                "/api/v1/comandas/" + b.id() + "/itens/" + itemSuco + "/cancelamento",
                new Cancelamento("Lançado errado"));
        pagar(b, FormaPagamento.DINHEIRO, "50.00");
        fechar(b);
        // C: 200 g, comanda cancelada com autorização
        Comanda c = comanda(200, false);
        autorizado("/api/v1/comandas/" + c.id() + "/cancelamento", new Cancelamento("Cliente desistiu"));

        RelatorioDeVendas depois = relatorio(hoje);

        RelatorioDeVendas.Resumo r0 = antes.resumo();
        RelatorioDeVendas.Resumo r1 = depois.resumo();
        assertThat(r1.comandas() - r0.comandas()).isEqualTo(2);
        assertThat(r1.total().subtract(r0.total())).isEqualByComparingTo("60.97");
        assertThat(r1.pesoGramas() - r0.pesoGramas()).isEqualTo(820);
        assertThat(r1.descontos().subtract(r0.descontos())).isEqualByComparingTo("4.85");
        assertThat(r1.itensCancelados() - r0.itensCancelados()).isEqualTo(1);
        assertThat(r1.valorCancelado().subtract(r0.valorCancelado())).isEqualByComparingTo("8.50");

        assertThat(forma(depois, FormaPagamento.PIX).subtract(forma(antes, FormaPagamento.PIX)))
                .isEqualByComparingTo("40.00");
        assertThat(forma(depois, FormaPagamento.DINHEIRO).subtract(forma(antes, FormaPagamento.DINHEIRO)))
                .as("dinheiro abatido, sem o troco")
                .isEqualByComparingTo("20.97");
        assertThat(depois.porOperador())
                .filteredOn(o -> o.operador().equals(operadorDoCaixa.nome()))
                .singleElement()
                .satisfies(o -> {
                    assertThat(o.comandas()).isEqualTo(2);
                    assertThat(o.total()).isEqualByComparingTo("60.97");
                });

        assertThat(depois.itensCancelados())
                .filteredOn(i -> i.comanda() == b.numero())
                .singleElement()
                .satisfies(i -> {
                    assertThat(i.descricao()).contains("Suco");
                    assertThat(i.valor()).isEqualByComparingTo("8.50");
                    assertThat(i.operador()).isEqualTo(operadorDoCaixa.nome());
                    assertThat(i.autorizador()).isEqualTo(gerente.nome());
                });
        assertThat(depois.comandasCanceladas())
                .filteredOn(x -> x.comanda() == c.numero())
                .singleElement()
                .satisfies(x -> {
                    assertThat(x.total()).isEqualByComparingTo("13.98");
                    assertThat(x.autorizador()).isEqualTo(gerente.nome());
                });
        assertThat(depois.descontos())
                .filteredOn(d -> d.comanda() == a.numero())
                .singleElement()
                .satisfies(d -> {
                    assertThat(d.valor()).isEqualByComparingTo("4.85");
                    assertThat(d.motivo()).isEqualTo("Cliente frequente");
                    assertThat(d.autorizador()).isEqualTo(gerente.nome());
                });

        // Conferência com o banco: o total vendido é o que foi pago nas comandas fechadas no dia, e as horas somam
        // o total.
        BigDecimal pagoNoDia = jdbc.sql("""
                        SELECT coalesce(sum(p.valor), 0) FROM vendas_pagamento p
                          JOIN vendas_comanda c ON c.id = p.comanda_id
                         WHERE c.status = 'FECHADA' AND c.fechada_em >= :inicio AND c.fechada_em < :fim
                        """)
                .param("inicio", Timestamp.from(hoje.atStartOfDay(FUSO).toInstant()))
                .param("fim", Timestamp.from(hoje.plusDays(1).atStartOfDay(FUSO).toInstant()))
                .query(BigDecimal.class)
                .single();
        assertThat(r1.total()).isEqualByComparingTo(pagoNoDia);
        assertThat(depois.porHora().stream()
                        .map(RelatorioDeVendas.PorHora::total)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(r1.total());
        assertThat(r1.ticketMedio())
                .isEqualByComparingTo(
                        r1.total().divide(BigDecimal.valueOf(r1.comandas()), 2, java.math.RoundingMode.HALF_UP));
    }

    @Test
    void soQuemVeRelatoriosEPeriodoValido() {
        HttpResponse<String> semPermissao =
                cliente.get("/api/v1/relatorios/vendas?de=2026-01-01&ate=2026-01-01", caixa.cabecalhos());
        HttpResponse<String> invertido =
                cliente.get("/api/v1/relatorios/vendas?de=2026-01-02&ate=2026-01-01", gerencia.cabecalhos());
        HttpResponse<String> semVendas =
                cliente.get("/api/v1/relatorios/vendas?de=2001-01-01&ate=2001-01-01", gerencia.cabecalhos());

        assertThat(codigo(semPermissao)).isEqualTo("SEM_PERMISSAO");
        assertThat(codigo(invertido)).isEqualTo("REQUISICAO_INVALIDA");
        RelatorioDeVendas vazio = json.readValue(semVendas.body(), RelatorioDeVendas.class);
        assertThat(vazio.resumo().comandas()).isZero();
        assertThat(vazio.resumo().ticketMedio()).isEqualByComparingTo("0");
    }

    private RelatorioDeVendas relatorio(LocalDate dia) {
        HttpResponse<String> resposta =
                cliente.get("/api/v1/relatorios/vendas?de=" + dia + "&ate=" + dia, gerencia.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(200);
        return json.readValue(resposta.body(), RelatorioDeVendas.class);
    }

    private Comanda comanda(int gramas, boolean comSuco) {
        int numero = ThreadLocalRandom.current().nextInt(50_000, 99_999);
        HttpResponse<String> pesagem = cliente.post(
                "/api/v1/comandas/por-numero/" + numero + "/pesagens",
                json.writeValueAsString(new LancarPesagem(buffet.id(), gramas)),
                balanca.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        if (!comSuco) {
            return json.readValue(pesagem.body(), Comanda.class);
        }
        return json.readValue(
                cliente.post(
                                "/api/v1/comandas/por-numero/" + numero + "/itens",
                                json.writeValueAsString(new LancarItem(suco.id(), 1)),
                                caixa.cabecalhosCom(
                                        Cabecalhos.IDEMPOTENCY_KEY,
                                        UUID.randomUUID().toString()))
                        .body(),
                Comanda.class);
    }

    private void autorizado(String caminho, Object corpo) {
        HttpResponse<String> resposta = cliente.post(
                caminho,
                json.writeValueAsString(corpo),
                caixa.cabecalhosCom(Cabecalhos.AUTORIZADOR_PIN, gerente.pin()));
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(200);
    }

    private void pagar(Comanda comanda, FormaPagamento forma, String valor) {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/comandas/" + comanda.id() + "/pagamentos",
                json.writeValueAsString(new RegistrarPagamento(forma, new BigDecimal(valor))),
                caixa.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
    }

    private void fechar(Comanda comanda) {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/comandas/" + comanda.id() + "/fechamento",
                json.writeValueAsString(new FecharComanda(null, null)),
                caixa.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(200);
    }

    private static BigDecimal forma(RelatorioDeVendas relatorio, FormaPagamento forma) {
        return relatorio.porForma().stream()
                .filter(f -> f.forma() == forma)
                .map(RelatorioDeVendas.PorForma::valor)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }

    private String codigo(HttpResponse<String> resposta) {
        return Optional.ofNullable(
                        json.readValue(resposta.body(), ProblemaApi.class).codigo())
                .orElse("");
    }
}
