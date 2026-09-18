package com.suxberger.erp.servidor.catalogo;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.BALANCA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.catalogo.Categoria;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.SalvarCategoria;
import com.suxberger.erp.contrato.catalogo.SalvarProduto;
import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.ClienteWsDeTeste;
import com.suxberger.erp.servidor.suporte.DadosDeTeste;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
class CatalogoIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    @Autowired
    private CatalogoApi catalogo;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;
    private TerminalDeTeste gerente;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        gerente = acessos.logado(acessos.novoOperador(GERENTE));
    }

    @Test
    void cadastraProdutoPorQuiloEUnitarioEOsTerminaisSaoAvisados() throws Exception {
        Categoria buffet = criarCategoria(DadosDeTeste.nomeUnico("Buffet"));
        TerminalDeTeste balanca = acessos.logado(acessos.novoOperador(BALANCA));

        Produto quilo;
        try (ClienteWsDeTeste ws = new ClienteWsDeTeste(porta, balanca)) {
            quilo = criarProduto(new SalvarProduto(
                    "Buffet por quilo", buffet.id(), TipoProduto.POR_QUILO, new BigDecimal("69.90"), null, true));
            assertThat(ws.esperar("CATALOGO_ALTERADO")).isPresent();
        }
        Produto suco = criarProduto(new SalvarProduto(
                "Suco de laranja", buffet.id(), TipoProduto.UNITARIO, new BigDecimal("8.5"), null, true));

        List<Produto> vistosPelaBalanca = json.readValue(
                cliente.get("/api/v1/produtos?ativos=true", balanca.cabecalhos())
                        .body(),
                new TypeReference<List<Produto>>() {});
        assertThat(vistosPelaBalanca).extracting(Produto::id).contains(quilo.id(), suco.id());
        assertThat(suco.preco()).isEqualByComparingTo("8.50");
        assertThat(catalogo.produto(quilo.id()))
                .hasValueSatisfying(p -> assertThat(p.tipo()).isEqualTo(TipoProduto.POR_QUILO));
    }

    @Test
    void produtoInativoSaiDaListaDeAtivos() {
        Categoria bebidas = criarCategoria(DadosDeTeste.nomeUnico("Bebidas"));
        Produto refri = criarProduto(new SalvarProduto(
                "Refrigerante", bebidas.id(), TipoProduto.UNITARIO, new BigDecimal("6.00"), null, true));

        cliente.put(
                "/api/v1/produtos/" + refri.id(),
                json.writeValueAsString(new SalvarProduto(
                        "Refrigerante", bebidas.id(), TipoProduto.UNITARIO, new BigDecimal("6.00"), null, false)),
                gerente.cabecalhos());

        List<Produto> ativos = json.readValue(
                cliente.get("/api/v1/produtos?ativos=true", gerente.cabecalhos())
                        .body(),
                new TypeReference<List<Produto>>() {});
        assertThat(ativos).extracting(Produto::id).doesNotContain(refri.id());
    }

    @Test
    void precoPrecisaSerPositivo() {
        Categoria categoria = criarCategoria(DadosDeTeste.nomeUnico("Sobremesas"));

        HttpResponse<String> resposta = cliente.post(
                "/api/v1/produtos",
                json.writeValueAsString(
                        new SalvarProduto("Pudim", categoria.id(), TipoProduto.UNITARIO, BigDecimal.ZERO, null, true)),
                gerente.cabecalhos());

        assertThat(resposta.statusCode()).isEqualTo(400);
        assertThat(json.readValue(resposta.body(), ProblemaApi.class).campos())
                .anySatisfy(c -> assertThat(c.campo()).isEqualTo("preco"));
    }

    @Test
    void operadorSemGerenciarCadastrosSoLe() {
        TerminalDeTeste balanca = acessos.logado(acessos.novoOperador(BALANCA));

        assertThat(cliente.get("/api/v1/categorias", balanca.cabecalhos()).statusCode())
                .isEqualTo(200);
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/categorias",
                json.writeValueAsString(new SalvarCategoria("Proibida", 1)),
                balanca.cabecalhos());
        assertThat(json.readValue(resposta.body(), ProblemaApi.class).codigo()).isEqualTo("SEM_PERMISSAO");
    }

    private Categoria criarCategoria(String nome) {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/categorias", json.writeValueAsString(new SalvarCategoria(nome, 1)), gerente.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Categoria.class);
    }

    private Produto criarProduto(SalvarProduto dados) {
        HttpResponse<String> resposta =
                cliente.post("/api/v1/produtos", json.writeValueAsString(dados), gerente.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Produto.class);
    }
}
