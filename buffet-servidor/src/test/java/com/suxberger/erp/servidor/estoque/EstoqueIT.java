package com.suxberger.erp.servidor.estoque;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.estoque.MovimentoEstoque;
import com.suxberger.erp.contrato.estoque.RegistrarEntrada;
import com.suxberger.erp.contrato.estoque.RegistrarInventario;
import com.suxberger.erp.contrato.estoque.SalvarInsumo;
import com.suxberger.erp.contrato.estoque.TipoMovimentoEstoque;
import com.suxberger.erp.contrato.estoque.Unidade;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.DadosDeTeste;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
class EstoqueIT {

    static final UUID COZINHA = UUID.fromString("01920000-0000-7000-8000-000000000005");

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;
    private TerminalDeTeste gerente;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        gerente = acessos.logado(acessos.novoOperador(GERENTE));
    }

    @Test
    void entradasPonderamOCustoEInventarioAjustaComExtrato() {
        Insumo arroz = criar("Arroz", Unidade.KG);

        entrada(arroz, "10", "50.00", UUID.randomUUID());
        UUID chave = UUID.randomUUID();
        entrada(arroz, "5", "40.00", chave);
        Insumo depois = entrada(arroz, "5", "40.00", chave);
        assertThat(depois.saldo()).as("a mesma chave não entra duas vezes").isEqualByComparingTo("15");
        assertThat(depois.custoMedio()).isEqualByComparingTo("6.0000");

        HttpResponse<String> contagem = cliente.post(
                "/api/v1/estoque/inventarios",
                json.writeValueAsString(new RegistrarInventario(arroz.id(), new BigDecimal("14"), "quebra")),
                comChave(UUID.randomUUID()));
        assertThat(json.readValue(contagem.body(), Insumo.class).saldo()).isEqualByComparingTo("14");

        List<MovimentoEstoque> extrato = json.readValue(
                cliente.get("/api/v1/estoque/insumos/" + arroz.id() + "/movimentos", gerente.cabecalhos())
                        .body(),
                new TypeReference<List<MovimentoEstoque>>() {});
        assertThat(extrato)
                .extracting(MovimentoEstoque::tipo)
                .containsExactly(
                        TipoMovimentoEstoque.AJUSTE, TipoMovimentoEstoque.ENTRADA, TipoMovimentoEstoque.ENTRADA);
        MovimentoEstoque ajuste = extrato.getFirst();
        assertThat(ajuste.quantidade()).isEqualByComparingTo("-1");
        assertThat(ajuste.valor()).isEqualByComparingTo("-6.00");
        assertThat(ajuste.descricao()).isEqualTo("Inventário: quebra");
        assertThat(ajuste.operador()).startsWith("Operador");
    }

    @Test
    void unidadeNaoMudaDepoisDeMovimentarENomeEhUnico() {
        Insumo oleo = criar("Óleo", Unidade.L);
        entrada(oleo, "9", "72.00", UUID.randomUUID());

        HttpResponse<String> mudarUnidade = cliente.put(
                "/api/v1/estoque/insumos/" + oleo.id(),
                json.writeValueAsString(new SalvarInsumo(oleo.nome(), Unidade.KG, BigDecimal.ZERO, true)),
                gerente.cabecalhos());
        HttpResponse<String> repetido = cliente.post(
                "/api/v1/estoque/insumos",
                json.writeValueAsString(new SalvarInsumo(oleo.nome().toUpperCase(), Unidade.L, BigDecimal.ZERO, true)),
                gerente.cabecalhos());

        assertThat(codigo(mudarUnidade)).isEqualTo("INSUMO_INVALIDO");
        assertThat(codigo(repetido)).isEqualTo("NOME_EM_USO");
    }

    @Test
    void cozinhaVeOsInsumosMasNaoMexeECaixaNemVe() {
        criar("Feijão", Unidade.KG);
        TerminalDeTeste cozinha = acessos.logado(acessos.novoOperador(COZINHA));
        TerminalDeTeste caixa = acessos.logado(acessos.novoOperador(CAIXA));

        assertThat(cliente.get("/api/v1/estoque/insumos", cozinha.cabecalhos()).statusCode())
                .isEqualTo(200);
        assertThat(codigo(cliente.post(
                        "/api/v1/estoque/insumos",
                        json.writeValueAsString(new SalvarInsumo("Sal", Unidade.KG, BigDecimal.ZERO, true)),
                        cozinha.cabecalhos())))
                .isEqualTo("SEM_PERMISSAO");
        assertThat(codigo(cliente.get("/api/v1/estoque/insumos", caixa.cabecalhos())))
                .isEqualTo("SEM_PERMISSAO");
    }

    private Insumo criar(String nome, Unidade unidade) {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/estoque/insumos",
                json.writeValueAsString(
                        new SalvarInsumo(DadosDeTeste.nomeUnico(nome), unidade, new BigDecimal("2"), true)),
                gerente.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Insumo.class);
    }

    private Insumo entrada(Insumo insumo, String quantidade, String valor, UUID chave) {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/estoque/entradas",
                json.writeValueAsString(new RegistrarEntrada(
                        insumo.id(), new BigDecimal(quantidade), new BigDecimal(valor), "Atacadão", "NF 123")),
                comChave(chave));
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Insumo.class);
    }

    private java.util.Map<String, String> comChave(UUID chave) {
        return gerente.cabecalhosCom(Cabecalhos.IDEMPOTENCY_KEY, chave.toString());
    }

    private String codigo(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class).codigo();
    }
}
