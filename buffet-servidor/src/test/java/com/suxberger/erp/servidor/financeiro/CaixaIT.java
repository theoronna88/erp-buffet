package com.suxberger.erp.servidor.financeiro;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.BALANCA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.contrato.financeiro.AbrirSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.AprovarFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.FechamentoAguardando;
import com.suxberger.erp.contrato.financeiro.FecharSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.MovimentoAvulso;
import com.suxberger.erp.contrato.financeiro.ResumoPorForma;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.contrato.financeiro.StatusSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ValorPorForma;
import com.suxberger.erp.contrato.vendas.AplicarDesconto;
import com.suxberger.erp.contrato.vendas.Cancelamento;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ComandaResumo;
import com.suxberger.erp.contrato.vendas.FecharComanda;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.LancarItem;
import com.suxberger.erp.contrato.vendas.LancarPesagem;
import com.suxberger.erp.contrato.vendas.RegistrarPagamento;
import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal;
import com.suxberger.erp.contrato.ws.CaixaFechamentoDecidido;
import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste.OperadorDeTeste;
import com.suxberger.erp.servidor.suporte.Aguardar;
import com.suxberger.erp.servidor.suporte.CatalogoDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.ClienteWsDeTeste;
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
import tools.jackson.core.type.TypeReference;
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
    void sangriaESuprimentoEntramNoDinheiroEsperadoEOCaixaQueBateFechaDireto() {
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

        // Dinheiro esperado: 100 + 14,85 + 50 − 20 = 144,85; crédito 30,00. Contagem certa: fecha sem aprovação.
        HttpResponse<String> resposta = fecharCaixa(sessao.id(), contagem("144.85", "30.00"), null, UUID.randomUUID());

        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(200);
        ConferenciaCaixa conferencia = json.readValue(resposta.body(), ConferenciaCaixa.class);
        assertThat(conferencia.status()).isEqualTo(StatusSessaoCaixa.FECHADA);
        assertThat(conferencia.divergente()).isFalse();
        assertThat(conferencia.comandasFechadas()).isEqualTo(1);
        assertThat(codigo(cliente.get("/api/v1/caixa/sessoes/atual", caixa.cabecalhos())))
                .isEqualTo("CAIXA_FECHADO");
    }

    @Test
    void sobraNumaFormaNaoCompensaFaltaNoutraEExigeJustificativa() {
        SessaoCaixa sessao = caixaComVendaEmCreditoEDinheiro();
        // Tudo contado como dinheiro: a diferença total dá zero, mas crédito e dinheiro não batem.
        List<ValorPorForma> tudoEmDinheiro = contagem("144.85", "0.00");

        ConferenciaCaixa previa = json.readValue(
                cliente.post(
                                "/api/v1/caixa/sessoes/" + sessao.id() + "/conferencia",
                                json.writeValueAsString(new FecharSessaoCaixa(tudoEmDinheiro, null)),
                                caixa.cabecalhos())
                        .body(),
                ConferenciaCaixa.class);
        assertThat(previa.diferencaTotal()).isEqualByComparingTo("0");
        assertThat(previa.divergente()).isTrue();
        assertThat(previa.linhas())
                .filteredOn(l -> !l.bate())
                .extracting(ConferenciaCaixa.Linha::forma)
                .containsExactlyInAnyOrder(FormaPagamento.DINHEIRO, FormaPagamento.CREDITO);
        assertThat(sessaoAtual().status()).as("a prévia não fecha nada").isEqualTo(StatusSessaoCaixa.ABERTA);

        assertThat(codigo(fecharCaixa(sessao.id(), tudoEmDinheiro, " ", UUID.randomUUID())))
                .isEqualTo("JUSTIFICATIVA_OBRIGATORIA");
    }

    @Test
    void caixaQueNaoBateAguardaOGerenteEBloqueiaOCaixa() {
        SessaoCaixa sessao = caixaComVendaEmCreditoEDinheiro();

        ConferenciaCaixa pendente = json.readValue(
                fecharCaixa(sessao.id(), contagem("144.85", "0.00"), "Lancei o cartão como dinheiro", UUID.randomUUID())
                        .body(),
                ConferenciaCaixa.class);

        assertThat(pendente.status()).isEqualTo(StatusSessaoCaixa.AGUARDANDO_APROVACAO);
        assertThat(pendente.justificativa()).isEqualTo("Lancei o cartão como dinheiro");
        SessaoCaixa atual = sessaoAtual();
        assertThat(atual.status()).isEqualTo(StatusSessaoCaixa.AGUARDANDO_APROVACAO);
        assertThat(atual.conferencia().justificativa()).isEqualTo("Lancei o cartão como dinheiro");
        assertThat(codigo(cliente.post(
                        "/api/v1/caixa/sessoes",
                        json.writeValueAsString(new AbrirSessaoCaixa(BigDecimal.ZERO)),
                        caixa.cabecalhos())))
                .isEqualTo("CAIXA_AGUARDANDO_APROVACAO");
        Comanda outra = comandaDe44e85(numeroLivre());
        assertThat(codigo(cliente.post(
                        "/api/v1/comandas/" + outra.id() + "/pagamentos",
                        json.writeValueAsString(new RegistrarPagamento(FormaPagamento.PIX, new BigDecimal("1.00"))),
                        caixa.cabecalhosCom(
                                Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()))))
                .isEqualTo("CAIXA_FECHADO");
    }

    @Test
    void gerenteCorrigeAContagemComParecerEAContagemDoOperadorFicaRegistrada() {
        SessaoCaixa sessao = caixaComVendaEmCreditoEDinheiro();
        fecharCaixa(sessao.id(), contagem("144.85", "0.00"), "Lancei o cartão como dinheiro", UUID.randomUUID());
        AprovarFechamentoCaixa correcao = new AprovarFechamentoCaixa(
                DecisaoFechamentoCaixa.CORRIGIDO,
                "Conferi os comprovantes: R$ 30 foram no crédito",
                contagem("114.85", "30.00"));

        assertThat(codigo(aprovar(sessao.id(), correcao, caixa)))
                .as("caixa não aprova")
                .isEqualTo("SEM_PERMISSAO");
        HttpResponse<String> resposta = aprovar(sessao.id(), correcao, caixa.withAutorizador(gerente.pin()));

        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(200);
        ConferenciaCaixa corrigida = json.readValue(resposta.body(), ConferenciaCaixa.class);
        assertThat(corrigida.status()).isEqualTo(StatusSessaoCaixa.FECHADA);
        assertThat(corrigida.decisao()).isEqualTo(DecisaoFechamentoCaixa.CORRIGIDO);
        assertThat(corrigida.parecer()).contains("comprovantes");
        assertThat(corrigida.divergente()).isFalse();
        assertThat(corrigida.linhas())
                .filteredOn(l -> l.forma() == FormaPagamento.DINHEIRO)
                .singleElement()
                .satisfies(l -> {
                    assertThat(l.contado()).isEqualByComparingTo("114.85");
                    assertThat(l.contadoPeloOperador()).isEqualByComparingTo("144.85");
                });
        UUID aprovador = jdbc.sql(
                        "SELECT autorizador_id FROM plataforma_auditoria WHERE acao = 'CORRIGIR_FECHAMENTO_CAIXA'"
                                + " AND entidade_id = :id")
                .param("id", sessao.id())
                .query(UUID.class)
                .single();
        assertThat(aprovador).isEqualTo(gerente.id());
        assertThat(abrirCaixa("50.00").status()).as("pode abrir de novo").isEqualTo(StatusSessaoCaixa.ABERTA);
    }

    @Test
    void gerenteAprovaAContagemDoOperadorComJustificativa() {
        SessaoCaixa sessao = caixaComVendaEmCreditoEDinheiro();
        fecharCaixa(sessao.id(), contagem("110.00", "30.00"), "Faltaram R$ 4,85 no dinheiro", UUID.randomUUID());

        ConferenciaCaixa aprovada = json.readValue(
                aprovar(
                                sessao.id(),
                                new AprovarFechamentoCaixa(
                                        DecisaoFechamentoCaixa.APROVADO,
                                        "Troco dado a mais; conversei com o operador",
                                        null),
                                caixa.withAutorizador(gerente.pin()))
                        .body(),
                ConferenciaCaixa.class);

        assertThat(aprovada.status()).isEqualTo(StatusSessaoCaixa.FECHADA);
        assertThat(aprovada.decisao()).isEqualTo(DecisaoFechamentoCaixa.APROVADO);
        assertThat(aprovada.diferencaTotal()).isEqualByComparingTo("-4.85");
        assertThat(aprovada.justificativa()).isEqualTo("Faltaram R$ 4,85 no dinheiro");
    }

    @Test
    void gerenteAprovaDeOutroTerminalEOCaixaEhAvisado() throws Exception {
        SessaoCaixa sessao = caixaComVendaEmCreditoEDinheiro();
        fecharCaixa(sessao.id(), contagem("110.00", "30.00"), "Faltaram R$ 4,85 no dinheiro", UUID.randomUUID());
        TerminalDeTeste gerencia = acessos.logado(gerente);

        List<FechamentoAguardando> pendentes = json.readValue(
                cliente.get("/api/v1/caixa/sessoes/aguardando-aprovacao", gerencia.cabecalhos())
                        .body(),
                new TypeReference<List<FechamentoAguardando>>() {});
        FechamentoAguardando pendente = pendentes.stream()
                .filter(f -> f.sessao().id().equals(sessao.id()))
                .findFirst()
                .orElseThrow();
        assertThat(pendente.operador()).startsWith("Operador");
        assertThat(pendente.terminal()).startsWith("Terminal");
        assertThat(pendente.sessao().conferencia().justificativa()).isEqualTo("Faltaram R$ 4,85 no dinheiro");

        try (ClienteWsDeTeste ws = new ClienteWsDeTeste(porta, caixa)) {
            HttpResponse<String> resposta = aprovar(
                    sessao.id(),
                    new AprovarFechamentoCaixa(DecisaoFechamentoCaixa.APROVADO, "Conferido na gerência", null),
                    gerencia);
            assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(200);

            MensagemWs aviso = ws.esperar("CAIXA_FECHAMENTO_DECIDIDO").orElseThrow();
            CaixaFechamentoDecidido dados = json.convertValue(aviso.dados(), CaixaFechamentoDecidido.class);
            assertThat(dados.sessaoId()).isEqualTo(sessao.id());
            assertThat(dados.decisao()).isEqualTo(DecisaoFechamentoCaixa.APROVADO);
        }

        ConferenciaCaixa conferencia = json.readValue(
                cliente.get("/api/v1/caixa/sessoes/" + sessao.id() + "/conferencia", caixa.cabecalhos())
                        .body(),
                ConferenciaCaixa.class);
        assertThat(conferencia.status()).isEqualTo(StatusSessaoCaixa.FECHADA);
        assertThat(conferencia.parecer()).isEqualTo("Conferido na gerência");
    }

    @Test
    void reabrirComAutorizacaoEstornaNoCaixaEFecharDeNovoRegistraOutraVez() {
        SessaoCaixa sessao = abrirCaixa("100.00");
        int numero = numeroLivre();
        Comanda comanda = comandaDe44e85(numero);
        pagar(comanda.id(), FormaPagamento.PIX, "44.85");
        fechar(comanda.id(), UUID.randomUUID(), new FecharComanda(null, null));
        Aguardar.ate("venda no caixa", () -> sessaoAtual().comandasFechadas() == 1);

        List<ComandaResumo> fechadas = json.readValue(
                cliente.get("/api/v1/comandas/fechadas-nesta-sessao", caixa.cabecalhos())
                        .body(),
                new TypeReference<List<ComandaResumo>>() {});
        assertThat(fechadas).extracting(ComandaResumo::id).contains(comanda.id());

        assertThat(codigo(reabrir(comanda.id(), caixa))).isEqualTo("SEM_PERMISSAO");

        HttpResponse<String> reaberta = reabrir(comanda.id(), caixa.withAutorizador(gerente.pin()));
        assertThat(reaberta.statusCode()).as(reaberta.body()).isEqualTo(200);
        assertThat(json.readValue(reaberta.body(), Comanda.class).status()).isEqualTo(StatusComanda.ABERTA);

        Aguardar.ate("estorno no caixa", () -> sessaoAtual().comandasFechadas() == 0);
        assertThat(resumo(sessaoAtual(), FormaPagamento.PIX).vendas()).isEqualByComparingTo("0");

        HttpResponse<String> deNovo = fechar(comanda.id(), UUID.randomUUID(), new FecharComanda(null, null));
        assertThat(deNovo.statusCode()).as(deNovo.body()).isEqualTo(200);
        Aguardar.ate("venda de novo no caixa", () -> sessaoAtual().comandasFechadas() == 1);
        assertThat(resumo(sessaoAtual(), FormaPagamento.PIX).vendas()).isEqualByComparingTo("44.85");
        assertThat(sessaoAtual().id()).isEqualTo(sessao.id());

        long auditada = jdbc.sql("SELECT count(*) FROM plataforma_auditoria WHERE acao = 'REABRIR_COMANDA'"
                        + " AND entidade_id = :id AND autorizador_id = :gerente")
                .param("id", comanda.id())
                .param("gerente", gerente.id())
                .query(Long.class)
                .single();
        assertThat(auditada).isEqualTo(1);
    }

    @Test
    void naoReabreSeONumeroJaFoiUsadoPorOutraComanda() {
        abrirCaixa("100.00");
        int numero = numeroLivre();
        Comanda comanda = comandaDe44e85(numero);
        pagar(comanda.id(), FormaPagamento.PIX, "44.85");
        fechar(comanda.id(), UUID.randomUUID(), new FecharComanda(null, null));
        assertThat(pesar(numero, 300).statusCode()).isEqualTo(201);

        HttpResponse<String> resposta = reabrir(comanda.id(), caixa.withAutorizador(gerente.pin()));

        assertThat(codigo(resposta)).isEqualTo("COMANDA_JA_ABERTA");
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

    // ---- não fecha o caixa com comanda aberta pendente ----

    @Test
    void naoConfereNemFechaComPagamentoLancadoNestaSessaoEmComandaAberta() {
        SessaoCaixa sessao = abrirCaixa("0.00");
        int numero = numeroLivre();
        Comanda comanda = comandaDe44e85(numero);
        pagar(comanda.id(), FormaPagamento.PIX, "44.85");

        HttpResponse<String> conferencia = conferirCaixa(caixa, sessao.id(), contagem("0.00", "0.00"));
        assertThat(codigo(conferencia)).isEqualTo("CAIXA_COM_COMANDA_ABERTA");
        assertThat(mensagem(conferencia))
                .isEqualTo("A comanda " + numero
                        + " tem pagamento lançado neste caixa e não foi fechada. Feche a comanda (F12) ou remova os"
                        + " pagamentos antes de fechar o caixa.");

        HttpResponse<String> fechamento = fecharCaixa(sessao.id(), contagem("0.00", "0.00"), null, UUID.randomUUID());
        assertThat(codigo(fechamento)).isEqualTo("CAIXA_COM_COMANDA_ABERTA");
        assertThat(sessaoAtual().status()).as("o caixa continua aberto").isEqualTo(StatusSessaoCaixa.ABERTA);
    }

    @Test
    void listaOsNumerosDasComandasComPagamentoNestaSessaoEmOrdem() {
        SessaoCaixa sessao = abrirCaixa("0.00");
        int menor = numeroLivre();
        int maior = menor + 1;
        pagar(comandaDe44e85(maior).id(), FormaPagamento.DINHEIRO, "44.85");
        pagar(comandaDe44e85(menor).id(), FormaPagamento.CREDITO, "44.85");

        HttpResponse<String> fechamento = fecharCaixa(sessao.id(), contagem("44.85", "44.85"), null, UUID.randomUUID());

        assertThat(codigo(fechamento)).isEqualTo("CAIXA_COM_COMANDA_ABERTA");
        assertThat(mensagem(fechamento))
                .startsWith("As comandas " + menor + ", " + maior + " têm pagamento lançado neste caixa");
    }

    @Test
    void comOutroCaixaAbertoFechaMesmoComComandaAbertaSemPagamentoDestaSessao() {
        limparSessoesAbertasEComandasAbertas();
        SessaoCaixa sessaoA = abrirCaixa("0.00");
        TerminalDeTeste caixaB = acessos.logado(acessos.novoOperador(CAIXA));
        abrirCaixaEm(caixaB, "0.00");
        comandaDe44e85(numeroLivre());

        HttpResponse<String> fechamento = fecharCaixa(sessaoA.id(), contagem("0.00", "0.00"), null, UUID.randomUUID());

        assertThat(fechamento.statusCode()).as(fechamento.body()).isEqualTo(200);
        assertThat(json.readValue(fechamento.body(), ConferenciaCaixa.class).status())
                .isEqualTo(StatusSessaoCaixa.FECHADA);
    }

    @Test
    void bloqueiaNoUltimoCaixaAbertoComComandaAbertaSemPagamento() {
        limparSessoesAbertasEComandasAbertas();
        SessaoCaixa sessao = abrirCaixa("0.00");
        int numero = numeroLivre();
        comandaDe44e85(numero);

        HttpResponse<String> fechamento = fecharCaixa(sessao.id(), contagem("0.00", "0.00"), null, UUID.randomUUID());

        assertThat(codigo(fechamento)).isEqualTo("CAIXA_COM_COMANDA_ABERTA");
        assertThat(mensagem(fechamento))
                .isEqualTo("Este é o último caixa aberto e ainda há uma comanda aberta (" + numero
                        + "). Feche ou cancele a comanda antes de fechar o caixa.");
    }

    @Test
    void fechaOUltimoCaixaQuandoNaoHaComandasAbertas() {
        limparSessoesAbertasEComandasAbertas();
        SessaoCaixa sessao = abrirCaixa("0.00");

        HttpResponse<String> fechamento = fecharCaixa(sessao.id(), contagem("0.00", "0.00"), null, UUID.randomUUID());

        assertThat(fechamento.statusCode()).as(fechamento.body()).isEqualTo(200);
        assertThat(json.readValue(fechamento.body(), ConferenciaCaixa.class).status())
                .isEqualTo(StatusSessaoCaixa.FECHADA);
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
        return abrirCaixaEm(caixa, fundo);
    }

    private SessaoCaixa abrirCaixaEm(TerminalDeTeste terminal, String fundo) {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/caixa/sessoes",
                json.writeValueAsString(new AbrirSessaoCaixa(new BigDecimal(fundo))),
                terminal.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), SessaoCaixa.class);
    }

    /**
     * Fecha (via SQL, ignorando as regras de negócio) qualquer sessão de caixa e comanda deixada aberta por outro
     * teste, para poder testar de forma determinística a regra do "último caixa aberto" (seção 10.5 do plano): o
     * banco é compartilhado por toda a suíte de testes de integração.
     */
    private void limparSessoesAbertasEComandasAbertas() {
        jdbc.sql("UPDATE financeiro_sessao_caixa SET status = 'FECHADA', fechada_em = now() WHERE status = 'ABERTA'")
                .update();
        jdbc.sql("UPDATE vendas_comanda SET status = 'CANCELADA' WHERE status = 'ABERTA'")
                .update();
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

    /** Caixa com fundo de R$ 100 e uma comanda de R$ 44,85 paga com R$ 30 no crédito e R$ 14,85 em dinheiro. */
    private SessaoCaixa caixaComVendaEmCreditoEDinheiro() {
        SessaoCaixa sessao = abrirCaixa("100.00");
        Comanda comanda = comandaDe44e85(numeroLivre());
        pagar(comanda.id(), FormaPagamento.CREDITO, "30.00");
        pagar(comanda.id(), FormaPagamento.DINHEIRO, "14.85");
        fechar(comanda.id(), UUID.randomUUID(), new FecharComanda(null, null));
        Aguardar.ate("recebimentos no caixa", () -> sessaoAtual().comandasFechadas() == 1);
        return sessao;
    }

    private static List<ValorPorForma> contagem(String dinheiro, String credito) {
        return List.of(
                new ValorPorForma(FormaPagamento.DINHEIRO, new BigDecimal(dinheiro)),
                new ValorPorForma(FormaPagamento.CREDITO, new BigDecimal(credito)));
    }

    private HttpResponse<String> fecharCaixa(
            UUID sessao, List<ValorPorForma> contado, String justificativa, UUID chave) {
        return cliente.post(
                "/api/v1/caixa/sessoes/" + sessao + "/fechamento",
                json.writeValueAsString(new FecharSessaoCaixa(contado, justificativa)),
                caixa.cabecalhosCom(Cabecalhos.IDEMPOTENCY_KEY, chave.toString()));
    }

    private HttpResponse<String> conferirCaixa(TerminalDeTeste terminal, UUID sessao, List<ValorPorForma> contado) {
        return cliente.post(
                "/api/v1/caixa/sessoes/" + sessao + "/conferencia",
                json.writeValueAsString(new FecharSessaoCaixa(contado, null)),
                terminal.cabecalhos());
    }

    private HttpResponse<String> aprovar(UUID sessao, AprovarFechamentoCaixa decisao, TerminalDeTeste terminal) {
        return cliente.post(
                "/api/v1/caixa/sessoes/" + sessao + "/aprovacao",
                json.writeValueAsString(decisao),
                terminal.cabecalhos());
    }

    private HttpResponse<String> reabrir(UUID comanda, TerminalDeTeste terminal) {
        return cliente.post(
                "/api/v1/comandas/" + comanda + "/reabertura",
                json.writeValueAsString(new Cancelamento("Forma de pagamento errada")),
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

    private String mensagem(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class).detail();
    }

    private static int numeroLivre() {
        return ThreadLocalRandom.current().nextInt(10_000, 49_999);
    }
}
