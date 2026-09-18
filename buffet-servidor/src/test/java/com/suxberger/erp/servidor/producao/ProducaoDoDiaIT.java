package com.suxberger.erp.servidor.producao;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.contrato.estoque.MovimentoEstoque;
import com.suxberger.erp.contrato.estoque.TipoMovimentoEstoque;
import com.suxberger.erp.contrato.estoque.Unidade;
import com.suxberger.erp.contrato.producao.DestinoSobra;
import com.suxberger.erp.contrato.producao.LancamentoProducao;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.ProducaoDoDia;
import com.suxberger.erp.contrato.producao.RegistrarProducao;
import com.suxberger.erp.contrato.producao.RegistrarSobra;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.contrato.producao.Sobra;
import com.suxberger.erp.contrato.vendas.Cancelamento;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste.OperadorDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.DadosDeTeste;
import com.suxberger.erp.servidor.suporte.EstoqueDeTeste;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
class ProducaoDoDiaIT {

    static final UUID COZINHA = UUID.fromString("01920000-0000-7000-8000-000000000005");

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;
    private TerminalDeTeste gerencia;
    private OperadorDeTeste gerente;
    private TerminalDeTeste cozinha;
    private EstoqueDeTeste estoque;
    private UUID arroz;
    private Preparacao arrozBranco;
    private final LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        gerente = acessos.novoOperador(GERENTE);
        gerencia = acessos.logado(gerente);
        cozinha = acessos.logado(acessos.novoOperador(COZINHA));
        estoque = new EstoqueDeTeste(cliente, gerencia);
        arroz = estoque.insumo("Arroz", Unidade.KG, "10", "60.00");
        UUID oleo = estoque.insumo("Óleo", Unidade.L, "9", "72.00");
        UUID sal = estoque.insumo("Sal", Unidade.KG, "1", "2.00");
        HttpResponse<String> criada = cliente.post(
                "/api/v1/producao/preparacoes",
                json.writeValueAsString(new SalvarPreparacao(
                        DadosDeTeste.nomeUnico("Arroz branco"),
                        new BigDecimal("2.5"),
                        true,
                        List.of(item(arroz, "1"), item(oleo, "0.05"), item(sal, "0.02")))),
                gerencia.cabecalhos());
        arrozBranco = json.readValue(criada.body(), Preparacao.class);
    }

    @Test
    void produzirBaixaOsInsumosECancelarDevolve() {
        UUID chave = UUID.randomUUID();
        LancamentoProducao lancamento = produzir("5", chave);
        produzir("5", chave);

        // 2 kg de arroz × 6,00 + 0,1 L de óleo × 8,00 + 0,04 kg de sal × 2,00
        assertThat(lancamento.custo()).isEqualByComparingTo("12.88");
        assertThat(estoque.consultar(arroz).saldo())
                .as("a mesma chave não baixa duas vezes")
                .isEqualByComparingTo("8");

        Sobra sobra = sobra("Cuba 3", "1.2", DestinoSobra.DESCARTE);
        assertThat(codigo(post(
                        "/api/v1/producao/sobras",
                        new RegistrarSobra(
                                hoje, arrozBranco.id(), "Cuba 4", new BigDecimal("4"), DestinoSobra.DESCARTE),
                        cozinha.cabecalhosCom(
                                Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()))))
                .as("sobra maior que o produzido")
                .isEqualTo("PRODUCAO_INVALIDA");

        ProducaoDoDia dia = dia();
        ProducaoDoDia.PorPreparacao total = dia.porPreparacao().stream()
                .filter(p -> p.preparacaoId().equals(arrozBranco.id()))
                .findFirst()
                .orElseThrow();
        assertThat(total.produzidoKg()).isEqualByComparingTo("5");
        assertThat(total.custo()).isEqualByComparingTo("12.88");
        assertThat(total.sobraKg()).isEqualByComparingTo("1.2");

        String cancelamento = "/api/v1/producao/lancamentos/" + lancamento.id() + "/cancelamento";
        Cancelamento motivo = new Cancelamento("Digitou 5 em vez de 0,5");
        assertThat(codigo(post(cancelamento, motivo, cozinha.cabecalhos()))).isEqualTo("SEM_PERMISSAO");
        TerminalDeTeste comPin = cozinha.withAutorizador(gerente.pin());
        assertThat(codigo(post(cancelamento, motivo, comPin.cabecalhos())))
                .as("as sobras passariam do produzido")
                .isEqualTo("PRODUCAO_INVALIDA");

        assertThat(cliente.delete("/api/v1/producao/sobras/" + sobra.id(), cozinha.cabecalhos())
                        .statusCode())
                .isEqualTo(204);
        HttpResponse<String> cancelado = post(cancelamento, motivo, comPin.cabecalhos());
        assertThat(cancelado.statusCode()).as(cancelado.body()).isEqualTo(200);
        assertThat(json.readValue(cancelado.body(), LancamentoProducao.class).cancelado())
                .isTrue();

        assertThat(estoque.consultar(arroz).saldo()).isEqualByComparingTo("10");
        assertThat(estoque.consultar(arroz).custoMedio()).isEqualByComparingTo("6.0000");
        List<MovimentoEstoque> extrato = json.readValue(
                cliente.get("/api/v1/estoque/insumos/" + arroz + "/movimentos", gerencia.cabecalhos())
                        .body(),
                new TypeReference<List<MovimentoEstoque>>() {});
        assertThat(extrato)
                .extracting(MovimentoEstoque::tipo)
                .containsExactly(
                        TipoMovimentoEstoque.ESTORNO_PRODUCAO,
                        TipoMovimentoEstoque.PRODUCAO,
                        TipoMovimentoEstoque.ENTRADA);
        assertThat(dia().porPreparacao()).noneMatch(p -> p.preparacaoId().equals(arrozBranco.id()));
    }

    @Test
    void naoLancaProducaoDeAmanha() {
        HttpResponse<String> resposta = post(
                "/api/v1/producao/lancamentos",
                new RegistrarProducao(hoje.plusDays(1), arrozBranco.id(), BigDecimal.ONE),
                cozinha.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));

        assertThat(codigo(resposta)).isEqualTo("PRODUCAO_INVALIDA");
    }

    private LancamentoProducao produzir(String kg, UUID chave) {
        HttpResponse<String> resposta = post(
                "/api/v1/producao/lancamentos",
                new RegistrarProducao(hoje, arrozBranco.id(), new BigDecimal(kg)),
                cozinha.cabecalhosCom(Cabecalhos.IDEMPOTENCY_KEY, chave.toString()));
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), LancamentoProducao.class);
    }

    private Sobra sobra(String cuba, String kg, DestinoSobra destino) {
        HttpResponse<String> resposta = post(
                "/api/v1/producao/sobras",
                new RegistrarSobra(hoje, arrozBranco.id(), cuba, new BigDecimal(kg), destino),
                cozinha.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Sobra.class);
    }

    private ProducaoDoDia dia() {
        return json.readValue(
                cliente.get("/api/v1/producao/dia?data=" + hoje, cozinha.cabecalhos())
                        .body(),
                ProducaoDoDia.class);
    }

    private HttpResponse<String> post(String caminho, Object corpo, java.util.Map<String, String> cabecalhos) {
        return cliente.post(caminho, json.writeValueAsString(corpo), cabecalhos);
    }

    private static SalvarPreparacao.Item item(UUID insumo, String quantidade) {
        return new SalvarPreparacao.Item(insumo, new BigDecimal(quantidade));
    }

    private String codigo(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class).codigo();
    }
}
