package com.suxberger.erp.servidor.suporte;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.estoque.RegistrarEntrada;
import com.suxberger.erp.contrato.estoque.SalvarInsumo;
import com.suxberger.erp.contrato.estoque.Unidade;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;

/** Insumos com entrada inicial, pela API, para os testes de produção. */
public class EstoqueDeTeste {

    private final ClienteHttp cliente;
    private final TerminalDeTeste gerente;
    private final JsonMapper json = JsonMapper.builder().build();

    public EstoqueDeTeste(ClienteHttp cliente, TerminalDeTeste gerente) {
        this.cliente = cliente;
        this.gerente = gerente;
    }

    /** Insumo novo (nome único) com uma entrada de {@code quantidade} por {@code valor}. */
    public UUID insumo(String nome, Unidade unidade, String quantidade, String valor) {
        HttpResponse<String> criado = cliente.post(
                "/api/v1/estoque/insumos",
                json.writeValueAsString(new SalvarInsumo(DadosDeTeste.nomeUnico(nome), unidade, BigDecimal.ZERO, true)),
                gerente.cabecalhos());
        assertThat(criado.statusCode()).as(criado.body()).isEqualTo(201);
        UUID id = json.readValue(criado.body(), Insumo.class).id();
        entrada(id, quantidade, valor);
        return id;
    }

    public Insumo entrada(UUID insumo, String quantidade, String valor) {
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/estoque/entradas",
                json.writeValueAsString(
                        new RegistrarEntrada(insumo, new BigDecimal(quantidade), new BigDecimal(valor), null, null)),
                gerente.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Insumo.class);
    }

    public Insumo consultar(UUID insumo) {
        Insumo[] todos = json.readValue(
                cliente.get("/api/v1/estoque/insumos", gerente.cabecalhos()).body(), Insumo[].class);
        return java.util.Arrays.stream(todos)
                .filter(i -> i.id().equals(insumo))
                .findFirst()
                .orElseThrow();
    }
}
