package com.suxberger.erp.servidor.producao;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.contrato.estoque.Unidade;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.DadosDeTeste;
import com.suxberger.erp.servidor.suporte.EstoqueDeTeste;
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
class FichasTecnicasIT {

    static final UUID COZINHA = UUID.fromString("01920000-0000-7000-8000-000000000005");

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;
    private TerminalDeTeste gerente;
    private EstoqueDeTeste estoque;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        gerente = acessos.logado(acessos.novoOperador(GERENTE));
        estoque = new EstoqueDeTeste(cliente, gerente);
    }

    @Test
    void custoPorKgPeloCustoMedioDoEstoque() {
        UUID arroz = estoque.insumo("Arroz", Unidade.KG, "10", "60.00");
        UUID oleo = estoque.insumo("Óleo", Unidade.L, "9", "72.00");
        UUID sal = estoque.insumo("Sal", Unidade.KG, "1", "2.00");

        Preparacao criada = salvar(new SalvarPreparacao(
                DadosDeTeste.nomeUnico("Arroz branco"),
                new BigDecimal("2.5"),
                true,
                List.of(item(arroz, "1"), item(oleo, "0.05"), item(sal, "0.02"))));

        assertThat(criada.custoReceita()).isEqualByComparingTo("6.44");
        assertThat(criada.custoPorKg()).isEqualByComparingTo("2.5760");
        assertThat(criada.itens()).extracting(i -> i.unidade()).containsExactly(Unidade.KG, Unidade.L, Unidade.KG);

        estoque.entrada(arroz, "10", "80.00");
        List<Preparacao> todas = json.readValue(
                cliente.get("/api/v1/producao/preparacoes", gerente.cabecalhos())
                        .body(),
                new TypeReference<List<Preparacao>>() {});
        Preparacao atual = todas.stream()
                .filter(p -> p.id().equals(criada.id()))
                .findFirst()
                .orElseThrow();
        // Arroz a (60 + 80) ÷ 20 = 7,00/kg: receita 7,44, custo/kg 2,976
        assertThat(atual.custoPorKg()).isEqualByComparingTo("2.9760");
    }

    @Test
    void insumoInexistenteEhRecusadoECozinhaSoConsulta() {
        HttpResponse<String> inexistente = cliente.post(
                "/api/v1/producao/preparacoes",
                json.writeValueAsString(
                        new SalvarPreparacao("Fantasma", BigDecimal.ONE, true, List.of(item(UUID.randomUUID(), "1")))),
                gerente.cabecalhos());
        TerminalDeTeste cozinha = acessos.logado(acessos.novoOperador(COZINHA));
        HttpResponse<String> criarPelaCozinha = cliente.post(
                "/api/v1/producao/preparacoes",
                json.writeValueAsString(
                        new SalvarPreparacao("Qualquer", BigDecimal.ONE, true, List.of(item(UUID.randomUUID(), "1")))),
                cozinha.cabecalhos());

        assertThat(codigo(inexistente)).isEqualTo("FICHA_TECNICA_INVALIDA");
        assertThat(codigo(criarPelaCozinha)).isEqualTo("SEM_PERMISSAO");
        assertThat(cliente.get("/api/v1/producao/preparacoes", cozinha.cabecalhos())
                        .statusCode())
                .isEqualTo(200);
    }

    private Preparacao salvar(SalvarPreparacao dados) {
        HttpResponse<String> resposta =
                cliente.post("/api/v1/producao/preparacoes", json.writeValueAsString(dados), gerente.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Preparacao.class);
    }

    private static SalvarPreparacao.Item item(UUID insumo, String quantidade) {
        return new SalvarPreparacao.Item(insumo, new BigDecimal(quantidade));
    }

    private String codigo(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class).codigo();
    }
}
