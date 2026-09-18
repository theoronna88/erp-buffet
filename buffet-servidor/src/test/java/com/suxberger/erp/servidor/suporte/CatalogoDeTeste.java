package com.suxberger.erp.servidor.suporte;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.catalogo.Categoria;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.SalvarCategoria;
import com.suxberger.erp.contrato.catalogo.SalvarProduto;
import com.suxberger.erp.contrato.catalogo.TipoProduto;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import tools.jackson.databind.json.JsonMapper;

/** Produtos para testes de vendas, criados pela API com um gerente. */
public class CatalogoDeTeste {

    private final JsonMapper json = JsonMapper.builder().build();
    private final ClienteHttp cliente;
    private final TerminalDeTeste gerente;
    private Categoria categoria;

    public CatalogoDeTeste(ClienteHttp cliente, TerminalDeTeste gerente) {
        this.cliente = cliente;
        this.gerente = gerente;
    }

    public Produto porQuilo(String preco) {
        return produto("Buffet " + DadosDeTeste.nomeUnico(""), TipoProduto.POR_QUILO, preco);
    }

    public Produto unitario(String nome, String preco) {
        return produto(nome + DadosDeTeste.nomeUnico(""), TipoProduto.UNITARIO, preco);
    }

    private Produto produto(String nome, TipoProduto tipo, String preco) {
        if (categoria == null) {
            HttpResponse<String> resposta = cliente.post(
                    "/api/v1/categorias",
                    json.writeValueAsString(new SalvarCategoria(DadosDeTeste.nomeUnico("Categoria"), 1)),
                    gerente.cabecalhos());
            categoria = json.readValue(resposta.body(), Categoria.class);
        }
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/produtos",
                json.writeValueAsString(
                        new SalvarProduto(nome, categoria.id(), tipo, new BigDecimal(preco), null, true)),
                gerente.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Produto.class);
    }
}
