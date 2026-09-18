package com.suxberger.erp.servidor.vendas;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.BALANCA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.contrato.vendas.AbrirComanda;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ComandaResumo;
import com.suxberger.erp.contrato.vendas.LancarItem;
import com.suxberger.erp.contrato.vendas.LancarPesagem;
import com.suxberger.erp.contrato.vendas.TipoItem;
import com.suxberger.erp.contrato.ws.ComandaAlterada;
import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.CatalogoDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.ClienteWsDeTeste;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
class ComandasIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;
    private TerminalDeTeste balanca;
    private TerminalDeTeste caixa;
    private Produto buffet;
    private Produto suco;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        balanca = acessos.logado(acessos.novoOperador(BALANCA));
        caixa = acessos.logado(acessos.novoOperador(CAIXA));
        CatalogoDeTeste catalogo = new CatalogoDeTeste(cliente, acessos.logado(acessos.novoOperador(GERENTE)));
        buffet = catalogo.porQuilo("69.90");
        suco = catalogo.unitario("Suco", "8.50");
    }

    @Test
    void balancaPesa520GramasNumaComandaNovaEOutroTerminalEhAvisado() throws Exception {
        int numero = numeroLivre();
        try (ClienteWsDeTeste outroTerminal = new ClienteWsDeTeste(porta, caixa)) {
            HttpResponse<String> resposta = pesar(numero, 520, UUID.randomUUID());

            assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
            Comanda comanda = json.readValue(resposta.body(), Comanda.class);
            assertThat(comanda.numero()).isEqualTo(numero);
            assertThat(comanda.itens()).singleElement().satisfies(item -> {
                assertThat(item.tipo()).isEqualTo(TipoItem.PESADO);
                assertThat(item.pesoGramas()).isEqualTo(520);
                assertThat(item.valorTotal()).isEqualByComparingTo("36.35");
                assertThat(item.terminalId()).isEqualTo(balanca.id());
            });
            assertThat(comanda.total()).isEqualByComparingTo("36.35");

            MensagemWs aviso = outroTerminal.esperar("COMANDA_ALTERADA").orElseThrow();
            assertThat(json.convertValue(aviso.dados(), ComandaAlterada.class).numero())
                    .isEqualTo(numero);
        }
    }

    @Test
    void repetirAMesmaPesagemComAMesmaChaveNaoDuplicaOItem() {
        int numero = numeroLivre();
        UUID chave = UUID.randomUUID();

        pesar(numero, 520, chave);
        HttpResponse<String> repetida = pesar(numero, 520, chave);

        assertThat(repetida.headers().firstValue(Cabecalhos.IDEMPOTENCY_REPLAYED))
                .hasValue("true");
        assertThat(comandaAberta(numero).itens()).hasSize(1);
    }

    @Test
    void pesagemSemChaveDeIdempotenciaEhRecusada() {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/comandas/por-numero/" + numeroLivre() + "/pesagens",
                json.writeValueAsString(new LancarPesagem(buffet.id(), 520)),
                balanca.cabecalhos());

        assertThat(codigo(resposta)).isEqualTo("CHAVE_IDEMPOTENCIA_AUSENTE");
    }

    @Test
    void variasPesagensEItensNaMesmaComandaSomam() {
        int numero = numeroLivre();
        pesar(numero, 520, UUID.randomUUID());
        pesar(numero, 300, UUID.randomUUID());
        HttpResponse<String> resposta = lancarItem(caixa, numero, suco.id(), 2);

        Comanda comanda = json.readValue(resposta.body(), Comanda.class);
        // 36,35 + 20,97 + 2 × 8,50
        assertThat(comanda.itens()).hasSize(3);
        assertThat(comanda.total()).isEqualByComparingTo("74.32");
    }

    @Test
    void produtoPorQuiloComoItemEPesoAbaixoDoMinimoSaoRecusados() {
        int numero = numeroLivre();

        assertThat(codigo(lancarItem(caixa, numero, buffet.id(), 1))).isEqualTo("PRODUTO_INVALIDO");
        assertThat(codigo(pesar(numero, 10, UUID.randomUUID()))).isEqualTo("PESO_ABAIXO_DO_MINIMO");
    }

    @Test
    void caixaNaoOperaBalanca() {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/comandas/por-numero/" + numeroLivre() + "/pesagens",
                json.writeValueAsString(new LancarPesagem(buffet.id(), 520)),
                caixa.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));

        assertThat(codigo(resposta)).isEqualTo("SEM_PERMISSAO");
    }

    @Test
    void numeroJaAbertoNaoAbreDeNovoEConsultaPorNumeroFunciona() {
        int numero = numeroLivre();
        HttpResponse<String> primeira = abrir(numero);
        HttpResponse<String> segunda = abrir(numero);

        assertThat(primeira.statusCode()).isEqualTo(201);
        assertThat(codigo(segunda)).isEqualTo("COMANDA_JA_ABERTA");
        assertThat(comandaAberta(numero).numero()).isEqualTo(numero);
        assertThat(codigo(cliente.get("/api/v1/comandas/por-numero/" + numeroLivre(), caixa.cabecalhos())))
                .isEqualTo("COMANDA_NAO_ENCONTRADA");
        List<ComandaResumo> abertas = json.readValue(
                cliente.get("/api/v1/comandas/abertas", caixa.cabecalhos()).body(),
                new TypeReference<List<ComandaResumo>>() {});
        assertThat(abertas).extracting(ComandaResumo::numero).contains(numero);
    }

    @Test
    void duasAberturasSimultaneasDoMesmoNumeroAbremUmaSo() {
        int numero = numeroLivre();

        List<HttpResponse<String>> respostas = simultaneas(() -> abrir(numero), () -> abrir(numero));

        assertThat(respostas).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 409);
    }

    @Test
    void duasPesagensSimultaneasNaMesmaComandaResultamEmDoisItens() {
        int numero = numeroLivre();
        pesar(numero, 100, UUID.randomUUID());
        UUID chaveA = UUID.randomUUID();
        UUID chaveB = UUID.randomUUID();

        List<HttpResponse<String>> respostas =
                simultaneas(() -> pesar(numero, 520, chaveA), () -> pesar(numero, 610, chaveB));

        // Quem recebeu 409 repete com a mesma chave, como o terminal faz sem o operador perceber.
        if (respostas.get(0).statusCode() == 409) {
            assertThat(pesar(numero, 520, chaveA).statusCode()).isEqualTo(201);
        }
        if (respostas.get(1).statusCode() == 409) {
            assertThat(pesar(numero, 610, chaveB).statusCode()).isEqualTo(201);
        }
        assertThat(comandaAberta(numero).itens())
                .extracting(i -> i.pesoGramas())
                .containsExactlyInAnyOrder(100, 520, 610);
    }

    @Test
    void duasPesagensSimultaneasNumNumeroNovoFicamNaMesmaComanda() {
        int numero = numeroLivre();
        UUID chaveA = UUID.randomUUID();
        UUID chaveB = UUID.randomUUID();

        List<HttpResponse<String>> respostas =
                simultaneas(() -> pesar(numero, 520, chaveA), () -> pesar(numero, 610, chaveB));
        if (respostas.get(0).statusCode() == 409) {
            pesar(numero, 520, chaveA);
        }
        if (respostas.get(1).statusCode() == 409) {
            pesar(numero, 610, chaveB);
        }

        assertThat(comandaAberta(numero).itens()).hasSize(2);
    }

    @SafeVarargs
    private static List<HttpResponse<String>> simultaneas(
            java.util.function.Supplier<HttpResponse<String>>... chamadas) {
        List<CompletableFuture<HttpResponse<String>>> futuras = java.util.Arrays.stream(chamadas)
                .map(CompletableFuture::supplyAsync)
                .toList();
        return futuras.stream().map(CompletableFuture::join).toList();
    }

    private HttpResponse<String> abrir(int numero) {
        return cliente.post("/api/v1/comandas", json.writeValueAsString(new AbrirComanda(numero)), caixa.cabecalhos());
    }

    private HttpResponse<String> pesar(int numero, int gramas, UUID chave) {
        return cliente.post(
                "/api/v1/comandas/por-numero/" + numero + "/pesagens",
                json.writeValueAsString(new LancarPesagem(buffet.id(), gramas)),
                balanca.cabecalhosCom(Cabecalhos.IDEMPOTENCY_KEY, chave.toString()));
    }

    private HttpResponse<String> lancarItem(TerminalDeTeste terminal, int numero, UUID produto, int quantidade) {
        return cliente.post(
                "/api/v1/comandas/por-numero/" + numero + "/itens",
                json.writeValueAsString(new LancarItem(produto, quantidade)),
                terminal.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
    }

    private Comanda comandaAberta(int numero) {
        HttpResponse<String> resposta = cliente.get("/api/v1/comandas/por-numero/" + numero, caixa.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(200);
        return json.readValue(resposta.body(), Comanda.class);
    }

    private String codigo(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class).codigo();
    }

    private static int numeroLivre() {
        return ThreadLocalRandom.current().nextInt(10_000, 49_999);
    }

    @SuppressWarnings("unused")
    private static Map<String, String> nada() {
        return Map.of();
    }
}
