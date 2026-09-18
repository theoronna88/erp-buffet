package com.suxberger.erp.servidor.relatorios;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.estoque.Unidade;
import com.suxberger.erp.contrato.producao.DestinoSobra;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.RegistrarProducao;
import com.suxberger.erp.contrato.producao.RegistrarSobra;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.contrato.relatorios.RelatorioDeProducao;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.DadosDeTeste;
import com.suxberger.erp.servidor.suporte.EstoqueDeTeste;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

/** Custo, desperdício e reaproveitamento num dia passado só deste teste (sem vendas: CMV vazio). */
@TesteDeIntegracao
class RelatorioDeProducaoIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void sobrasValoradasAoCustoDoDiaEDesperdicioPorPreparacao() {
        ClienteHttp cliente = new ClienteHttp(porta);
        TerminalDeTeste gerente = acessos.logado(acessos.novoOperador(GERENTE));
        EstoqueDeTeste estoque = new EstoqueDeTeste(cliente, gerente);
        LocalDate dia =
                LocalDate.of(1995, 1, 1).plusDays(ThreadLocalRandom.current().nextInt(0, 3000));
        UUID arroz = estoque.insumo("Arroz", Unidade.KG, "10", "60.00");
        UUID oleo = estoque.insumo("Óleo", Unidade.L, "9", "72.00");
        UUID sal = estoque.insumo("Sal", Unidade.KG, "1", "2.00");
        Preparacao preparacao = json.readValue(
                cliente.post(
                                "/api/v1/producao/preparacoes",
                                json.writeValueAsString(new SalvarPreparacao(
                                        DadosDeTeste.nomeUnico("Arroz branco"),
                                        new BigDecimal("2.5"),
                                        true,
                                        List.of(
                                                new SalvarPreparacao.Item(arroz, BigDecimal.ONE),
                                                new SalvarPreparacao.Item(oleo, new BigDecimal("0.05")),
                                                new SalvarPreparacao.Item(sal, new BigDecimal("0.02"))))),
                                gerente.cabecalhos())
                        .body(),
                Preparacao.class);

        post(
                cliente,
                gerente,
                "/api/v1/producao/lancamentos",
                new RegistrarProducao(dia, preparacao.id(), new BigDecimal("5")));
        post(
                cliente,
                gerente,
                "/api/v1/producao/lancamentos",
                new RegistrarProducao(dia, preparacao.id(), new BigDecimal("2.5")));
        post(
                cliente,
                gerente,
                "/api/v1/producao/sobras",
                new RegistrarSobra(dia, preparacao.id(), "1", new BigDecimal("0.9"), DestinoSobra.DESCARTE));
        post(
                cliente,
                gerente,
                "/api/v1/producao/sobras",
                new RegistrarSobra(dia, preparacao.id(), "2", new BigDecimal("0.6"), DestinoSobra.REAPROVEITAMENTO));

        RelatorioDeProducao relatorio = json.readValue(
                cliente.get("/api/v1/relatorios/producao?de=" + dia + "&ate=" + dia, gerente.cabecalhos())
                        .body(),
                RelatorioDeProducao.class);

        // 7,5 kg a R$ 2,576/kg = 19,32; descarte 0,9 kg = 2,32; reaproveitado 0,6 kg = 1,55
        RelatorioDeProducao.PorPreparacao linha = relatorio.porPreparacao().getFirst();
        assertThat(relatorio.porPreparacao()).hasSize(1);
        assertThat(linha.produzidoKg()).isEqualByComparingTo("7.5");
        assertThat(linha.custoProduzido()).isEqualByComparingTo("19.32");
        assertThat(linha.custoPorKg()).isEqualByComparingTo("2.5760");
        assertThat(linha.valorDescartado()).isEqualByComparingTo("2.32");
        assertThat(linha.valorReaproveitado()).isEqualByComparingTo("1.55");
        assertThat(linha.servidoKg()).isEqualByComparingTo("6.0");
        assertThat(linha.desperdicioPercentual()).isEqualByComparingTo("12.0");

        RelatorioDeProducao.Resumo resumo = relatorio.resumo();
        assertThat(resumo.custoDoDia()).isEqualByComparingTo("17.77");
        assertThat(resumo.valorDescartado()).isEqualByComparingTo("2.32");
        assertThat(resumo.desperdicioPercentual()).isEqualByComparingTo("12.0");
        assertThat(resumo.faturamento()).isEqualByComparingTo("0");
        assertThat(resumo.cmvPercentual()).as("sem vendas no dia").isNull();
    }

    private void post(ClienteHttp cliente, TerminalDeTeste terminal, String caminho, Object corpo) {
        HttpResponse<String> resposta = cliente.post(
                caminho,
                json.writeValueAsString(corpo),
                terminal.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
    }
}
