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
import com.suxberger.erp.contrato.vendas.LancarItem;
import com.suxberger.erp.contrato.vendas.LancarPesagem;
import com.suxberger.erp.contrato.vendas.RegistrarPagamento;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.CatalogoDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pico do almoço (aceite da Fase 6): 6 terminais ao mesmo tempo (4 balanças, 2 caixas) e 600 comandas, o mais rápido
 * possível (bem mais apertado que as 2 horas reais). Pesado: só roda com {@code -Dcarga=true}.
 */
@TesteDeIntegracao
@EnabledIfSystemProperty(named = "carga", matches = "true")
class CargaDoAlmocoIT {

    private static final int COMANDAS = 600;
    private static final int BALANCAS = 4;
    private static final int CAIXAS = 2;
    private static final long LIMITE_P95_MS = 300;

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();
    private final List<Long> pesagensMs = Collections.synchronizedList(new ArrayList<>());
    private final ConcurrentLinkedQueue<String> erros = new ConcurrentLinkedQueue<>();

    @Test
    void seisTerminaisSeiscentasComandas() throws Exception {
        ClienteHttp cliente = new ClienteHttp(porta);
        CatalogoDeTeste catalogo = new CatalogoDeTeste(cliente, acessos.logado(acessos.novoOperador(GERENTE)));
        Produto buffet = catalogo.porQuilo("69.90");
        Produto suco = catalogo.unitario("Suco", "8.50");
        List<TerminalDeTeste> balancas = new ArrayList<>();
        for (int i = 0; i < BALANCAS; i++) {
            balancas.add(acessos.logado(acessos.novoOperador(BALANCA)));
        }
        List<TerminalDeTeste> caixas = new ArrayList<>();
        for (int i = 0; i < CAIXAS; i++) {
            TerminalDeTeste caixa = acessos.logado(acessos.novoOperador(CAIXA));
            cliente.post(
                    "/api/v1/caixa/sessoes",
                    json.writeValueAsString(new AbrirSessaoCaixa(new BigDecimal("200.00"))),
                    caixa.cabecalhos());
            caixas.add(caixa);
        }

        int base = ThreadLocalRandom.current().nextInt(20_000, 90_000);
        BlockingQueue<Integer> paraPesar = new LinkedBlockingQueue<>();
        BlockingQueue<UUID> paraFechar = new LinkedBlockingQueue<>();
        for (int i = 0; i < COMANDAS; i++) {
            paraPesar.add(base + i);
        }
        AtomicInteger fechadas = new AtomicInteger();
        long inicio = System.nanoTime();
        try (ExecutorService terminais = Executors.newVirtualThreadPerTaskExecutor()) {
            for (TerminalDeTeste balanca : balancas) {
                terminais.submit(() -> {
                    Integer numero;
                    while ((numero = paraPesar.poll()) != null) {
                        UUID comanda = pesar(cliente, balanca, buffet, numero, 380);
                        if (ThreadLocalRandom.current().nextBoolean()) {
                            comanda = pesar(cliente, balanca, buffet, numero, 250);
                        }
                        if (ThreadLocalRandom.current().nextInt(3) == 0) {
                            post(
                                    cliente,
                                    balanca,
                                    "/api/v1/comandas/por-numero/" + numero + "/itens",
                                    new LancarItem(suco.id(), 1),
                                    true);
                        }
                        if (comanda != null) {
                            paraFechar.add(comanda);
                        }
                    }
                });
            }
            for (TerminalDeTeste caixa : caixas) {
                terminais.submit(() -> {
                    while (fechadas.get() + erros.size() < COMANDAS) {
                        UUID comanda = paraFechar.poll(200, TimeUnit.MILLISECONDS);
                        if (comanda == null) {
                            continue;
                        }
                        if (fechar(cliente, caixa, comanda)) {
                            fechadas.incrementAndGet();
                        }
                    }
                    return null;
                });
            }
        }
        long totalMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);

        List<Long> tempos = new ArrayList<>(pesagensMs);
        Collections.sort(tempos);
        long p50 = tempos.get(tempos.size() / 2);
        long p95 = tempos.get((int) (tempos.size() * 0.95));
        long maximo = tempos.getLast();
        System.out.printf(
                "CARGA: %d comandas em %d s; %d pesagens; pesagem p50=%d ms p95=%d ms máx=%d ms; erros=%d%n",
                fechadas.get(), totalMs / 1000, tempos.size(), p50, p95, maximo, erros.size());

        assertThat(erros).as("erros").isEmpty();
        assertThat(fechadas.get()).isEqualTo(COMANDAS);
        assertThat(p95).as("pesagem p95 (ms)").isLessThan(LIMITE_P95_MS);
    }

    private UUID pesar(ClienteHttp cliente, TerminalDeTeste balanca, Produto buffet, int numero, int gramas) {
        long inicio = System.nanoTime();
        HttpResponse<String> resposta = post(
                cliente,
                balanca,
                "/api/v1/comandas/por-numero/" + numero + "/pesagens",
                new LancarPesagem(buffet.id(), gramas),
                false);
        pesagensMs.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio));
        return resposta == null
                ? null
                : json.readValue(resposta.body(), Comanda.class).id();
    }

    private boolean fechar(ClienteHttp cliente, TerminalDeTeste caixa, UUID id) {
        HttpResponse<String> atual = cliente.get("/api/v1/comandas/" + id, caixa.cabecalhos());
        Comanda comanda = json.readValue(atual.body(), Comanda.class);
        if (comanda.restante().signum() > 0
                && post(
                                cliente,
                                caixa,
                                "/api/v1/comandas/" + id + "/pagamentos",
                                new RegistrarPagamento(FormaPagamento.PIX, comanda.restante()),
                                true)
                        == null) {
            return false;
        }
        return post(cliente, caixa, "/api/v1/comandas/" + id + "/fechamento", new FecharComanda(null, null), true)
                != null;
    }

    /** POST com chave de idempotência; erro vai para a lista (e devolve nulo). */
    private HttpResponse<String> post(
            ClienteHttp cliente, TerminalDeTeste terminal, String caminho, Object corpo, boolean registrarSoErro) {
        HttpResponse<String> resposta = cliente.post(
                caminho,
                json.writeValueAsString(corpo),
                terminal.cabecalhosCom(
                        Cabecalhos.IDEMPOTENCY_KEY, UUID.randomUUID().toString()));
        if (resposta.statusCode() >= 300) {
            erros.add(caminho + " → " + resposta.statusCode() + " " + resposta.body());
            return null;
        }
        return resposta;
    }
}
