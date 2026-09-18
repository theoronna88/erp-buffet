package com.suxberger.erp.servidor.relatorios;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.estoque.Unidade;
import com.suxberger.erp.contrato.producao.DestinoSobra;
import com.suxberger.erp.contrato.producao.LancamentoProducao;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

/**
 * Aceite da Fase 5: o dia de teste calculado à mão em {@code docs/aceite/fase5-dia-de-teste.csv}, lançado pela API
 * num dia passado só deste teste. Todo número conferido aqui está na planilha.
 */
@TesteDeIntegracao
class DiaDeTesteDaFase5IT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;
    private TerminalDeTeste gerente;
    private EstoqueDeTeste estoque;
    private final LocalDate dia =
            LocalDate.of(1980, 1, 1).plusDays(ThreadLocalRandom.current().nextInt(0, 5000));

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        gerente = acessos.logado(acessos.novoOperador(GERENTE));
        estoque = new EstoqueDeTeste(cliente, gerente);
    }

    @Test
    void custoDoDiaConfereComAPlanilha() {
        // 1. Entradas
        UUID arroz = estoque.insumo("Arroz", Unidade.KG, "20", "120.00");
        UUID feijao = estoque.insumo("Feijão", Unidade.KG, "10", "85.00");
        UUID oleo = estoque.insumo("Óleo", Unidade.L, "9", "72.00");
        UUID sal = estoque.insumo("Sal", Unidade.KG, "1", "2.00");
        UUID frango = estoque.insumo("Frango", Unidade.KG, "15", "187.50");
        UUID cebola = estoque.insumo("Cebola", Unidade.KG, "5", "22.50");
        UUID alho = estoque.insumo("Alho", Unidade.KG, "1", "30.00");

        // 2. Fichas técnicas
        Preparacao arrozBranco =
                preparacao("Arroz branco", "2.5", Map.of(arroz, "1", oleo, "0.05", sal, "0.02", alho, "0.01"));
        Preparacao feijaoCozido = preparacao(
                "Feijão", "2.4", Map.of(feijao, "1", cebola, "0.2", alho, "0.02", oleo, "0.03", sal, "0.02"));
        Preparacao frangoAssado = preparacao(
                "Frango assado", "2.4", Map.of(frango, "3", cebola, "0.3", alho, "0.03", oleo, "0.1", sal, "0.03"));
        assertThat(arrozBranco.custoReceita()).isEqualByComparingTo("6.74");
        assertThat(arrozBranco.custoPorKg()).isEqualByComparingTo("2.6960");
        assertThat(feijaoCozido.custoReceita()).isEqualByComparingTo("10.28");
        assertThat(feijaoCozido.custoPorKg()).isEqualByComparingTo("4.2833");
        assertThat(frangoAssado.custoReceita()).isEqualByComparingTo("40.61");
        assertThat(frangoAssado.custoPorKg()).isEqualByComparingTo("16.9208");

        // 3. Produção do dia
        assertThat(produzir(arrozBranco, "5").custo()).isEqualByComparingTo("13.48");
        assertThat(produzir(arrozBranco, "5").custo()).isEqualByComparingTo("13.48");
        assertThat(produzir(feijaoCozido, "6").custo()).isEqualByComparingTo("25.70");
        assertThat(produzir(frangoAssado, "4.8").custo()).isEqualByComparingTo("81.22");

        // 4. Sobras por cuba
        sobra(arrozBranco, "1", "1.2", DestinoSobra.DESCARTE);
        sobra(arrozBranco, "2", "0.8", DestinoSobra.REAPROVEITAMENTO);
        sobra(feijaoCozido, "3", "0.9", DestinoSobra.DESCARTE);
        sobra(frangoAssado, "4", "0.6", DestinoSobra.REAPROVEITAMENTO);

        RelatorioDeProducao relatorio = json.readValue(
                cliente.get("/api/v1/relatorios/producao?de=" + dia + "&ate=" + dia, gerente.cabecalhos())
                        .body(),
                RelatorioDeProducao.class);

        // 5. Resultado por preparação
        Map<String, RelatorioDeProducao.PorPreparacao> linhas = relatorio.porPreparacao().stream()
                .collect(Collectors.toMap(RelatorioDeProducao.PorPreparacao::preparacao, Function.identity()));
        conferir(linhas.get(arrozBranco.nome()), "10", "26.96", "1.2", "3.24", "0.8", "2.16", "8.0", "12.0");
        conferir(linhas.get(feijaoCozido.nome()), "6", "25.70", "0.9", "3.86", "0", "0.00", "5.1", "15.0");
        conferir(linhas.get(frangoAssado.nome()), "4.8", "81.22", "0", "0.00", "0.6", "10.15", "4.2", "0.0");

        // 6. Resultado do dia
        RelatorioDeProducao.Resumo resumo = relatorio.resumo();
        assertThat(resumo.produzidoKg()).isEqualByComparingTo("20.8");
        assertThat(resumo.custoProduzido()).isEqualByComparingTo("133.88");
        assertThat(resumo.reaproveitadoKg()).isEqualByComparingTo("1.4");
        assertThat(resumo.valorReaproveitado()).isEqualByComparingTo("12.31");
        assertThat(resumo.custoDoDia()).isEqualByComparingTo("121.57");
        assertThat(resumo.descartadoKg()).isEqualByComparingTo("2.1");
        assertThat(resumo.valorDescartado()).isEqualByComparingTo("7.10");
        assertThat(resumo.desperdicioPercentual()).isEqualByComparingTo("10.1");
        assertThat(resumo.servidoKg()).isEqualByComparingTo("17.3");

        // 7. Estoque no fim do dia
        assertThat(estoque.consultar(arroz).saldo()).isEqualByComparingTo("16");
        assertThat(estoque.consultar(alho).saldo()).isEqualByComparingTo("0.85");
        assertThat(estoque.consultar(oleo).saldo()).isEqualByComparingTo("8.525");
    }

    private static void conferir(
            RelatorioDeProducao.PorPreparacao linha,
            String produzido,
            String custo,
            String descartado,
            String valorDescartado,
            String reaproveitado,
            String valorReaproveitado,
            String servido,
            String desperdicio) {
        assertThat(linha.produzidoKg()).isEqualByComparingTo(produzido);
        assertThat(linha.custoProduzido()).isEqualByComparingTo(custo);
        assertThat(linha.descartadoKg()).isEqualByComparingTo(descartado);
        assertThat(linha.valorDescartado()).isEqualByComparingTo(valorDescartado);
        assertThat(linha.reaproveitadoKg()).isEqualByComparingTo(reaproveitado);
        assertThat(linha.valorReaproveitado()).isEqualByComparingTo(valorReaproveitado);
        assertThat(linha.servidoKg()).isEqualByComparingTo(servido);
        assertThat(linha.desperdicioPercentual()).isEqualByComparingTo(desperdicio);
    }

    private Preparacao preparacao(String nome, String rendimento, Map<UUID, String> ficha) {
        List<SalvarPreparacao.Item> itens = ficha.entrySet().stream()
                .map(e -> new SalvarPreparacao.Item(e.getKey(), new BigDecimal(e.getValue())))
                .toList();
        HttpResponse<String> resposta = cliente.post(
                "/api/v1/producao/preparacoes",
                json.writeValueAsString(
                        new SalvarPreparacao(DadosDeTeste.nomeUnico(nome), new BigDecimal(rendimento), true, itens)),
                gerente.cabecalhos());
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return json.readValue(resposta.body(), Preparacao.class);
    }

    private LancamentoProducao produzir(Preparacao preparacao, String kg) {
        return json.readValue(
                post("/api/v1/producao/lancamentos", new RegistrarProducao(dia, preparacao.id(), new BigDecimal(kg))),
                LancamentoProducao.class);
    }

    private void sobra(Preparacao preparacao, String cuba, String kg, DestinoSobra destino) {
        post("/api/v1/producao/sobras", new RegistrarSobra(dia, preparacao.id(), cuba, new BigDecimal(kg), destino));
    }

    private String post(String caminho, Object corpo) {
        HttpResponse<String> resposta = cliente.post(
                caminho,
                json.writeValueAsString(corpo),
                gerente.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        assertThat(resposta.statusCode()).as(resposta.body()).isEqualTo(201);
        return resposta.body();
    }
}
