package com.suxberger.erp.servidor.plataforma.idempotencia;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.servidor.TestcontainersConfiguration;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.plataforma.Idempotente;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.SegurancaDeTesteConfig;
import java.net.URI;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

@Import({TestcontainersConfiguration.class, SegurancaDeTesteConfig.class, IdempotenciaIT.ApiDeTeste.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IdempotenciaIT {

    private static final String CAMINHO = "/teste/idempotencia/itens";

    @LocalServerPort
    private int porta;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private AtomicInteger execucoes;

    @Autowired
    private LimpezaIdempotencia limpeza;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        jdbc.sql("CREATE TABLE IF NOT EXISTS teste_item (id UUID PRIMARY KEY, nome TEXT NOT NULL)")
                .update();
        jdbc.sql("TRUNCATE teste_item, plataforma_idempotencia").update();
        execucoes.set(0);
    }

    @Test
    void repeticaoComAMesmaChaveDevolveARespostaOriginalSemExecutarDeNovo() {
        String chave = UUID.randomUUID().toString();

        HttpResponse<String> primeira = postar(chave, "{\"nome\":\"suco\"}");
        HttpResponse<String> segunda = postar(chave, "{\"nome\":\"suco\"}");

        assertThat(primeira.statusCode()).isEqualTo(201);
        assertThat(segunda.statusCode()).isEqualTo(201);
        assertThat(segunda.body()).isEqualTo(primeira.body());
        assertThat(segunda.headers().firstValue("Location"))
                .isEqualTo(primeira.headers().firstValue("Location"));
        assertThat(segunda.headers().firstValue(Cabecalhos.IDEMPOTENCY_REPLAYED))
                .hasValue("true");
        assertThat(execucoes).hasValue(1);
        assertThat(itensGravados()).isEqualTo(1);
    }

    @Test
    void mesmaChaveComOutroCorpoEhRecusada() {
        String chave = UUID.randomUUID().toString();
        postar(chave, "{\"nome\":\"suco\"}");

        HttpResponse<String> outra = postar(chave, "{\"nome\":\"refrigerante\"}");

        assertThat(outra.statusCode()).isEqualTo(422);
        assertThat(problema(outra).codigo()).isEqualTo(CodigoErro.CHAVE_IDEMPOTENCIA_REUTILIZADA.name());
        assertThat(execucoes).hasValue(1);
    }

    @Test
    void respostaDeErroNaoEhGravadaEOComandoEhDesfeito() {
        String chave = UUID.randomUUID().toString();

        HttpResponse<String> primeira = postar(chave, "{\"nome\":\"falha\"}");
        HttpResponse<String> segunda = postar(chave, "{\"nome\":\"falha\"}");

        assertThat(primeira.statusCode()).isEqualTo(422);
        assertThat(segunda.statusCode()).isEqualTo(422);
        assertThat(execucoes).as("a repetição executa de novo").hasValue(2);
        assertThat(itensGravados()).as("o insert do comando foi desfeito").isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM plataforma_idempotencia")
                        .query(Long.class)
                        .single())
                .isZero();
    }

    @Test
    void duasRequisicoesSimultaneasComAMesmaChaveExecutamUmaVez() {
        String chave = UUID.randomUUID().toString();

        List<HttpResponse<String>> respostas = List.of(
                        CompletableFuture.supplyAsync(() -> postar(chave, "{\"nome\":\"lento\"}")),
                        CompletableFuture.supplyAsync(() -> postar(chave, "{\"nome\":\"lento\"}")))
                .stream()
                .map(CompletableFuture::join)
                .toList();

        assertThat(respostas).allSatisfy(r -> assertThat(r.statusCode()).isEqualTo(201));
        assertThat(respostas.get(0).body()).isEqualTo(respostas.get(1).body());
        assertThat(execucoes).hasValue(1);
        assertThat(itensGravados()).isEqualTo(1);
    }

    @Test
    void endpointIdempotenteSemChaveEhRecusado() {
        HttpResponse<String> resposta = cliente.post(CAMINHO, "{\"nome\":\"suco\"}", Map.of());

        assertThat(resposta.statusCode()).isEqualTo(400);
        assertThat(problema(resposta).codigo()).isEqualTo(CodigoErro.CHAVE_IDEMPOTENCIA_AUSENTE.name());
        assertThat(execucoes).hasValue(0);
    }

    @Test
    void chaveQueNaoEhUuidEhRecusada() {
        HttpResponse<String> resposta = postar("nao-sou-uuid", "{\"nome\":\"suco\"}");

        assertThat(resposta.statusCode()).isEqualTo(400);
        assertThat(problema(resposta).codigo()).isEqualTo(CodigoErro.REQUISICAO_INVALIDA.name());
    }

    @Test
    void limpezaApagaSoAsChavesComMaisDe48Horas() {
        jdbc.sql("""
                        INSERT INTO plataforma_idempotencia (chave, metodo, caminho, hash_requisicao, criado_em)
                        VALUES (gen_random_uuid(), 'POST', '/x', 'h', now() - interval '49 hours'),
                               (gen_random_uuid(), 'POST', '/x', 'h', now() - interval '47 hours')
                        """).update();

        limpeza.limpar();

        assertThat(jdbc.sql("SELECT count(*) FROM plataforma_idempotencia")
                        .query(Long.class)
                        .single())
                .isEqualTo(1);
    }

    private HttpResponse<String> postar(String chave, String corpo) {
        return cliente.post(CAMINHO, corpo, Map.of(Cabecalhos.IDEMPOTENCY_KEY, chave));
    }

    private long itensGravados() {
        return jdbc.sql("SELECT count(*) FROM teste_item").query(Long.class).single();
    }

    private ProblemaApi problema(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ApiDeTeste {

        @Bean
        AtomicInteger execucoes() {
            return new AtomicInteger();
        }

        @Bean
        ControllerDeTeste controllerDeTeste(JdbcClient jdbc, AtomicInteger execucoes) {
            return new ControllerDeTeste(jdbc, execucoes);
        }
    }

    record Item(UUID id, String nome) {}

    @RestController
    static class ControllerDeTeste {

        private final JdbcClient jdbc;
        private final AtomicInteger execucoes;

        ControllerDeTeste(JdbcClient jdbc, AtomicInteger execucoes) {
            this.jdbc = jdbc;
            this.execucoes = execucoes;
        }

        @PostMapping(CAMINHO)
        @Idempotente
        @Transactional
        ResponseEntity<Item> criar(@RequestBody Item pedido) throws InterruptedException {
            execucoes.incrementAndGet();
            Item item = new Item(UUID.randomUUID(), pedido.nome());
            jdbc.sql("INSERT INTO teste_item (id, nome) VALUES (:id, :nome)")
                    .param("id", item.id())
                    .param("nome", item.nome())
                    .update();
            if (item.nome().equals("lento")) {
                Thread.sleep(500);
            }
            if (item.nome().equals("falha")) {
                throw new ErroNegocioException(CodigoErro.REGRA_DE_NEGOCIO, "Falha simulada depois do insert.");
            }
            return ResponseEntity.created(URI.create(CAMINHO + "/" + item.id())).body(item);
        }
    }
}
