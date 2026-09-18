package com.suxberger.erp.servidor.financeiro;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.BALANCA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.contrato.financeiro.AbrirSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.FecharSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.MovimentoAvulso;
import com.suxberger.erp.contrato.financeiro.ResumoPorForma;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ValorPorForma;
import com.suxberger.erp.contrato.vendas.AplicarDesconto;
import com.suxberger.erp.contrato.vendas.Cancelamento;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.FecharComanda;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.LancarItem;
import com.suxberger.erp.contrato.vendas.LancarPesagem;
import com.suxberger.erp.contrato.vendas.RegistrarPagamento;
import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste.OperadorDeTeste;
import com.suxberger.erp.servidor.suporte.Aguardar;
import com.suxberger.erp.servidor.suporte.CatalogoDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
class CaixaIT {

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
    private OperadorDeTeste gerente;
    private Produto buffet;
    private Produto suco;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        balanca = acessos.logado(acessos.novoOperador(BALANCA));
        caixa = acessos.logado(acessos.novoOperador(CAIXA));
        gerente = acessos.novoOperador(GERENTE);
        CatalogoDeTeste catalogo = new CatalogoDeTeste(cliente, acessos.logado(gerente));
        buffet = catalogo.porQuilo("69.90");
        suco = catalogo.unitario("Suco", "8.50");
    }

    @Test
    void pagamentoMistoFechaComTrocoLiberaONumeroERegistraNoCaixa() {
        SessaoCaixa sessao = abrirCaixa("100.00");
        int numero = numeroLivre();
        Comanda comanda = comandaDe44e85(numero);

        pagar(comanda.id(), FormaPagamento.PIX, "20.00");
        Comanda paga = pagar(comanda.id(), FormaPagamento.DINHEIRO, "50.00");
        assertThat(paga.restante()).isEqualByComparingTo("0");
        assertThat(paga.troco()).isEqualByComparingTo("25.15");

        HttpResponse<String> fechamento = fechar(comanda.id(), UUID.randomUUID(), new FecharComanda(null, null));
        assertThat(fechamento.statusCode()).as(fechamento.body()).isEqualTo(200);
        Comanda fechada = json.readValue(fechamento.body(), Comanda.class);
        assertThat(fechada.status()).isEqualTo(StatusComanda.FECHADA);
        assertThat(fechada.fechadaEm()).isNotNull();

        assertThat(pesar(numero, 300).statusCode())
                .as("o número volta a ficar livre")
                .isEqualTo(201);

        Aguardar.ate("recebimentos no caixa", () -> sessaoAtual().comandasFechadas() == 1);
        SessaoCaixa atual = sessaoAtual();
        assertThat(resumo(atual, FormaPagamento.PIX).vendas()).isEqualByComparingTo("20.00");
        assertThat(resumo(atual, FormaPagamento.DINHEIRO).vendas()).isEqualByComparingTo("24.85");
        assertThat(resumo(atual, FormaPagamento.DINHEIRO).esperado()).isEqualByComparingTo("124.85");
        assertThat(atual.id()).isEqualTo(sessao.id());
    }

    @Test
    void semCaixaAbertoNaoRecebeNaoDaDescontoNemFecha() {
        Comanda comanda = comandaDe44e85(numeroLivre());

        HttpResponse<String> pagamento = cliente.post(
                "/api/v1/comandas/" + comanda.id() + "/pagamentos",
                json.writeValueAsString(new RegistrarPagamento(FormaPagamento.PIX, new BigDecimal("44.85"))),
                caixa.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        HttpResponse<String> desconto = cliente.post(
                "/api/v1/comandas/" + comanda.id() + "/desconto",
                json.writeValueAsString(new AplicarDesconto(new BigDecimal("1.00"), "teste")),
                caixa.cabecalhosCom(Cabecalhos.AUTORIZADOR_PIN, gerente.pin()));

        assertThat(codigo(pagamento)).isEqualTo("CAIXA_FECHADO");
        assertThat(codigo(desconto)).isEqualTo("CAIXA_FECHADO");
        assertThat(codigo(fechar(comanda.id(), UUID.randomUUID(), new FecharComanda(null, null))))
                .isEqualTo("CAIXA_FECHADO");
    }

    @Test
    void repetirOFechamentoComAMesmaChaveNaoFechaDuasVezes() {
        abrirCaixa("0.00");
        Comanda comanda = comandaDe44e85(numeroLivre());
        pagar(comanda.id(), FormaPagamento.DEBITO, "44.85");
        UUID chave = UUID.randomUUID();

        HttpResponse<String> primeiro = fechar(comanda.id(), chave, new FecharComanda(null, null));
        HttpResponse<String> repetido = fechar(comanda.id(), chave, new FecharComanda(null, null));

        assertThat(primeiro.statusCode()).isEqualTo(200);
        assertThat(repetido.statusCode()).isEqualTo(200);
        assertThat(repetido.headers().firstValue(Cabecalhos.IDEMPOTENCY_REPLAYED))
                .hasValue("true");
        Aguardar.ate("recebimento no caixa", () -> sessaoAtual().comandasFechadas() == 1);
        assertThat(movimentosDaComanda(comanda.id())).isEqualTo(1);
    }

    @Test
    void doisFechamentosSimultaneosFechamUmaVezSo() {
        abrirCaixa("0.00");
        Comanda comanda = comandaDe44e85(numeroLivre());
        pagar(comanda.id(), FormaPagamento.PIX, "44.85");

        List<HttpResponse<String>> respostas = List.of(
                        CompletableFuture.supplyAsync(
                                () -> fechar(comanda.id(), UUID.randomUUID(), new FecharComanda(null, null))),
                        CompletableFuture.supplyAsync(
                                () -> fechar(comanda.id(), UUID.randomUUID(), new FecharComanda(null, null))))
                .stream()
                .map(CompletableFuture::join)
                .toList();

        assertThat(respostas).filteredOn(r -> r.statusCode() == 200).hasSize(1);
        Aguardar.ate("recebimento no caixa", () -> movimentosDaComanda(comanda.id()) == 1);
    }

    @Test
    void cpfNaNotaENotaGrandeFicamGravadosEDocumentoInvalidoEhRecusado() {
        abrirCaixa("0.00");
        Comanda comanda = comandaDe44e85(numeroLivre());
        pagar(comanda.id(), FormaPagamento.PIX, "44.85");

        assertThat(codigo(fechar(comanda.id(), UUID.randomUUID(), new FecharComanda("123", null))))
                .isEqualTo("DOCUMENTO_CONSUMIDOR_INVALIDO");
        Comanda fechada = json.readValue(
                fechar(
                                comanda.id(),
                                UUID.randomUUID(),
                                new FecharComanda("529.982.247-25", TipoDocumentoFiscal.NOTA_GRANDE))
                        .body(),
                Comanda.class);

        assertThat(fechada.documentoConsumidor()).isEqualTo("52998224725");
        assertThat(fechada.tipoDocumentoFiscal()).isEqualTo(TipoDocumentoFiscal.NOTA_GRANDE);
    }

    @Test
    void cancelarItemSemPinDeGerenteEhRecusadoEComPinEhAuditado() {
        Comanda comanda = comandaDe44e85(numeroLivre());
        UUID pesagem = comanda.itens().getFirst().id();
        String caminho = "/api/v1/comandas/" + comanda.id() + "/itens/" + pesagem + "/cancelamento";
        String corpo = json.writeValueAsString(new Cancelamento("Pesado na comanda errada"));

        assertThat(codigo(cliente.post(caminho, corpo, caixa.cabecalhos()))).isEqualTo("SEM_PERMISSAO");

        HttpResponse<String> autorizado =
                cliente.post(caminho, corpo, caixa.cabecalhosCom(Cabecalhos.AUTORIZADOR_PIN, gerente.pin()));
        assertThat(autorizado.statusCode()).as(autorizado.body()).isEqualTo(200);
        assertThat(json.readValue(autorizado.body(), Comanda.class).total()).isEqualByComparingTo("8.50");

        UUID autorizador = jdbc.sql(
                        "SELECT autorizador_id FROM plataforma_auditoria WHERE acao = 'CANCELAR_ITEM' AND entidade_id = :id")
                .param("id", comanda.id())
                .query(UUID.class)
                .single();
        assertThat(autorizador).isEqualTo(gerente.id());
    }

    @Test
    void descontoExigeAutorizacao() {
        abrirCaixa("0.00");
        Comanda comanda = comandaDe44e85(numeroLivre());
        String caminho = "/api/v1/comandas/" + comanda.id() + "/desconto";
        String corpo = json.writeValueAsString(new AplicarDesconto(new BigDecimal("4.85"), "Cliente frequente"));

        assertThat(codigo(cliente.post(caminho, corpo, caixa.cabecalhos()))).isEqualTo("SEM_PERMISSAO");
        Comanda comDesconto = json.readValue(
                cliente.post(caminho, corpo, caixa.cabecalhosCom(Cabecalhos.AUTORIZADOR_PIN, gerente.pin()))
                        .body(),
                Comanda.class);
        assertThat(comDesconto.total()).isEqualByComparingTo("40.00");
    }

    @Test
    void sangriaSuprimentoEConferenciaBatemComAsVendasPorForma() {
        SessaoCaixa sessao = abrirCaixa("100.00");
        Comanda comanda = comandaDe44e85(numeroLivre());
        pagar(comanda.id(), FormaPagamento.CREDITO, "30.00");
        pagar(comanda.id(), FormaPagamento.DINHEIRO, "14.85");
        fechar(comanda.id(), UUID.randomUUID(), new FecharComanda(null, null));
        Aguardar.ate("recebimentos no caixa", () -> sessaoAtual().comandasFechadas() == 1);

        assertThat(movimento(sessao.id(), "suprimentos", "50.00", caixa).statusCode())
                .isEqualTo(200);
        assertThat(codigo(movimento(sessao.id(), "sangrias", "20.00", caixa))).isEqualTo("SEM_PERMISSAO");
        assertThat(movimento(sessao.id(), "sangrias", "20.00", caixa.withAutorizador(gerente.pin()))
                        .statusCode())
                .isEqualTo(200);
        assertThat(codigo(movimento(sessao.id(), "sangrias", "1000.00", caixa.withAutorizador(gerente.pin()))))
                .isEqualTo("SALDO_INSUFICIENTE");

        // Dinheiro esperado: 100 + 14,85 + 50 − 20 = 144,85. Contamos 140,00 (faltam 4,85).
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/caixa/sessoes/" + sessao.id() + "/fechamento",
                json.writeValueAsString(new FecharSessaoCaixa(List.of(
                        new ValorPorForma(FormaPagamento.DINHEIRO, new BigDecimal("140.00")),
                        new ValorPorForma(FormaPagamento.CREDITO, new BigDecimal("30.00"))))),
                caixa.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));

        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(200);
        ConferenciaCaixa conferencia = json.readValue(resposta.body(), ConferenciaCaixa.class);
        assertThat(conferencia.comandasFechadas()).isEqualTo(1);
        assertThat(conferencia.linhas())
                .anySatisfy(l -> {
                    assertThat(l.forma()).isEqualTo(FormaPagamento.DINHEIRO);
                    assertThat(l.esperado()).isEqualByComparingTo("144.85");
                    assertThat(l.diferenca()).isEqualByComparingTo("-4.85");
                })
                .anySatisfy(l -> {
                    assertThat(l.forma()).isEqualTo(FormaPagamento.CREDITO);
                    assertThat(l.diferenca()).isEqualByComparingTo("0");
                });
        assertThat(conferencia.diferencaTotal()).isEqualByComparingTo("-4.85");
        assertThat(codigo(cliente.get("/api/v1/caixa/sessoes/atual", caixa.cabecalhos())))
                .isEqualTo("CAIXA_FECHADO");
    }

    @Test
    void segundaAberturaNoMesmoTerminalEhRecusada() {
        abrirCaixa("0.00");

        HttpResponse<String> resposta = cliente.post(
                "/api/v1/caixa/sessoes",
                json.writeValueAsString(new AbrirSessaoCaixa(BigDecimal.ZERO)),
                caixa.cabecalhos());

        assertThat(codigo(resposta)).isEqualTo("CAIXA_JA_ABERTO");
    }

    @Test
    void cancelarComandaAbertaLiberaONumero() {
        int numero = numeroLivre();
        Comanda comanda = comandaDe44e85(numero);

        HttpResponse<String> resposta = cliente.post(
                "/api/v1/comandas/" + comanda.id() + "/cancelamento",
                json.writeValueAsString(new Cancelamento("Cliente foi embora")),
                caixa.cabecalhosCom(Cabecalhos.AUTORIZADOR_PIN, gerente.pin()));

        assertThat(json.readValue(resposta.body(), Comanda.class).status()).isEqualTo(StatusComanda.CANCELADA);
        assertThat(pesar(numero, 200).statusCode()).isEqualTo(201);
    }

    // ---- apoio ----

    private Comanda comandaDe44e85(int numero) {
        pesar(numero, 520);
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/comandas/por-numero/" + numero + "/itens",
                json.writeValueAsString(new LancarItem(suco.id(), 1)),
                caixa.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        Comanda comanda = json.readValue(resposta.body(), Comanda.class);
        assertThat(comanda.total()).isEqualByComparingTo("44.85");
        return comanda;
    }

    private HttpResponse<String> pesar(int numero, int gramas) {
        return cliente.post(
                "/api/v1/comandas/por-numero/" + numero + "/pesagens",
                json.writeValueAsString(new LancarPesagem(buffet.id(), gramas)),
                balanca.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
    }

    private Comanda pagar(UUID comanda, FormaPagamento forma, String valor) {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/comandas/" + comanda + "/pagamentos",
                json.writeValueAsString(new RegistrarPagamento(forma, new BigDecimal(valor))),
                caixa.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Comanda.class);
    }

    private HttpResponse<String> fechar(UUID comanda, UUID chave, FecharComanda pedido) {
        return cliente.post(
                "/api/v1/comandas/" + comanda + "/fechamento",
                json.writeValueAsString(pedido),
                caixa.cabecalhosCom(Cabecalhos.IDEMPOTENCY_KEY, chave.toString()));
    }

    private SessaoCaixa abrirCaixa(String fundo) {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/caixa/sessoes",
                json.writeValueAsString(new AbrirSessaoCaixa(new BigDecimal(fundo))),
                caixa.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), SessaoCaixa.class);
    }

    private SessaoCaixa sessaoAtual() {
        return json.readValue(
                cliente.get("/api/v1/caixa/sessoes/atual", caixa.cabecalhos()).body(), SessaoCaixa.class);
    }

    private HttpResponse<String> movimento(UUID sessao, String tipo, String valor, TerminalDeTeste terminal) {
        return cliente.post(
                "/api/v1/caixa/sessoes/" + sessao + "/" + tipo,
                json.writeValueAsString(new MovimentoAvulso(new BigDecimal(valor), "teste")),
                terminal.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
    }

    private long movimentosDaComanda(UUID comanda) {
        return jdbc.sql("SELECT count(*) FROM financeiro_movimento_caixa WHERE comanda_id = :id")
                .param("id", comanda)
                .query(Long.class)
                .single();
    }

    private static ResumoPorForma resumo(SessaoCaixa sessao, FormaPagamento forma) {
        return sessao.resumo().stream()
                .filter(r -> r.forma() == forma)
                .findFirst()
                .orElseThrow();
    }

    private String codigo(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class).codigo();
    }

    private static int numeroLivre() {
        return ThreadLocalRandom.current().nextInt(10_000, 49_999);
    }
}
