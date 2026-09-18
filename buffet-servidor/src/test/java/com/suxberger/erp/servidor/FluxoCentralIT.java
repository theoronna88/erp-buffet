package com.suxberger.erp.servidor;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.BALANCA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.financeiro.AbrirSessaoCaixa;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.FecharComanda;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.LancarPesagem;
import com.suxberger.erp.contrato.vendas.RegistrarPagamento;
import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.contrato.ws.ComandaAlterada;
import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.Aguardar;
import com.suxberger.erp.servidor.suporte.CatalogoDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.ClienteWsDeTeste;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

/** Aceite da Fase 3 (seção 16 do plano): o fluxo central com dois terminais. */
@TesteDeIntegracao
class FluxoCentralIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void pesarNoTerminalAVerNoBEmMenosDeUmSegundoFecharNoBELiberarONumero() throws Exception {
        ClienteHttp cliente = new ClienteHttp(porta);
        TerminalDeTeste terminalA = acessos.logado(acessos.novoOperador(BALANCA));
        TerminalDeTeste terminalB = acessos.logado(acessos.novoOperador(CAIXA));
        Produto buffet = new CatalogoDeTeste(cliente, acessos.logado(acessos.novoOperador(GERENTE))).porQuilo("69.90");
        cliente.post(
                "/api/v1/caixa/sessoes",
                json.writeValueAsString(new AbrirSessaoCaixa(new BigDecimal("100.00"))),
                terminalB.cabecalhos());
        int numero = ThreadLocalRandom.current().nextInt(50_000, 99_999);

        Comanda pesada;
        try (ClienteWsDeTeste wsDoB = new ClienteWsDeTeste(porta, terminalB)) {
            long inicio = System.nanoTime();
            HttpResponse<String> pesagem = cliente.post(
                    "/api/v1/comandas/por-numero/" + numero + "/pesagens",
                    json.writeValueAsString(new LancarPesagem(buffet.id(), 520)),
                    terminalA.cabecalhosCom(
                            Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
            pesada = json.readValue(pesagem.body(), Comanda.class);

            MensagemWs aviso = wsDoB.esperar("COMANDA_ALTERADA").orElseThrow();
            Duration ate = Duration.ofNanos(System.nanoTime() - inicio);
            assertThat(json.convertValue(aviso.dados(), ComandaAlterada.class).comandaId())
                    .isEqualTo(pesada.id());
            assertThat(ate).as("aviso no terminal B").isLessThan(Duration.ofSeconds(1));
        }

        // O terminal B busca a comanda por REST, recebe o pagamento e fecha.
        Comanda noB = json.readValue(
                cliente.get("/api/v1/comandas/por-numero/" + numero, terminalB.cabecalhos())
                        .body(),
                Comanda.class);
        assertThat(noB.total()).isEqualByComparingTo("36.35");
        cliente.post(
                "/api/v1/comandas/" + noB.id() + "/pagamentos",
                json.writeValueAsString(new RegistrarPagamento(FormaPagamento.DINHEIRO, new BigDecimal("40.00"))),
                terminalB.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        HttpResponse<String> fechamento = cliente.post(
                "/api/v1/comandas/" + noB.id() + "/fechamento",
                json.writeValueAsString(new FecharComanda(null, null)),
                terminalB.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        Comanda fechada = json.readValue(fechamento.body(), Comanda.class);
        assertThat(fechada.status()).isEqualTo(StatusComanda.FECHADA);
        assertThat(fechada.troco()).isEqualByComparingTo("3.65");

        assertThat(cliente.get("/api/v1/comandas/por-numero/" + numero, terminalB.cabecalhos())
                        .statusCode())
                .as("o número volta a ficar livre")
                .isEqualTo(404);
        Aguardar.ate("recebimento no caixa", () -> contar("financeiro_movimento_caixa", fechada.id()) == 1);
        Aguardar.ate("documento fiscal", () -> contar("fiscal_documento", fechada.id()) == 1);
        assertThat(jdbc.sql("SELECT status FROM fiscal_documento WHERE comanda_id = :id")
                        .param("id", fechada.id())
                        .query(String.class)
                        .single())
                .isEqualTo("NAO_EMITIDO");
    }

    private long contar(String tabela, UUID comanda) {
        return jdbc.sql("SELECT count(*) FROM " + tabela + " WHERE comanda_id = :id")
                .param("id", comanda)
                .query(Long.class)
                .single();
    }
}
