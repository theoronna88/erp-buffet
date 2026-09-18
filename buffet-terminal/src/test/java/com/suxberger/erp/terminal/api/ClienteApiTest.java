package com.suxberger.erp.terminal.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ClienteApiTest {

    record Item(String nome) {}

    private HttpServer servidor;
    private final List<HttpExchange> recebidas = new CopyOnWriteArrayList<>();
    private final List<String> sinais = new CopyOnWriteArrayList<>();
    private ClienteApi cliente;

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        servidor.createContext("/item", troca -> responder(troca, 200, "application/json", "{\"nome\":\"suco\"}"));
        servidor.createContext(
                "/erro",
                troca -> responder(
                        troca,
                        422,
                        "application/problem+json",
                        "{\"status\":422,\"detail\":\"Comanda fechada\",\"codigo\":\"REGRA_DE_NEGOCIO\"}"));
        servidor.createContext("/indisponivel", troca -> responder(troca, 503, "text/plain", "manutenção"));
        servidor.start();
        cliente = clientePara(
                URI.create("http://localhost:" + servidor.getAddress().getPort()));
    }

    @AfterEach
    void descer() {
        servidor.stop(0);
    }

    @Test
    void leRespostaJsonEEnviaCabecalhosDeAutenticacao() {
        Item item = cliente.get("/item", Item.class);

        assertThat(item).isEqualTo(new Item("suco"));
        assertThat(recebidas.getFirst().getRequestHeaders().getFirst("X-Teste")).isEqualTo("autenticado");
        assertThat(sinais).containsExactly("respondeu");
    }

    @Test
    void healthVaiSemCredenciais() {
        servidor.createContext("/actuator/health", troca -> responder(troca, 200, "application/json", "{}"));

        assertThat(cliente.saudavel()).isTrue();
        assertThat(recebidas.getFirst().getRequestHeaders().containsKey("X-Teste"))
                .isFalse();
    }

    @Test
    void escritaLevaAChaveDeIdempotencia() {
        UUID chave = UUID.randomUUID();

        cliente.post("/item", new Item("suco"), Item.class, chave);

        assertThat(recebidas.getFirst().getRequestHeaders().getFirst("Idempotency-Key"))
                .isEqualTo(chave.toString());
    }

    @Test
    void respostaDeErroViraErroApiComOCodigo() {
        assertThatThrownBy(() -> cliente.get("/erro", Item.class))
                .isInstanceOfSatisfying(ErroApiException.class, erro -> {
                    assertThat(erro.codigo()).isEqualTo("REGRA_DE_NEGOCIO");
                    assertThat(erro.status()).isEqualTo(422);
                });
        assertThat(sinais).containsExactly("respondeu");
    }

    @Test
    void servidorForaDoArViraIndisponivelEAvisaOObservador() {
        servidor.stop(0);

        assertThatThrownBy(() -> cliente.get("/item", Item.class)).isInstanceOf(ServidorIndisponivelException.class);
        assertThat(sinais).containsExactly("não respondeu");
    }

    @Test
    void status503ViraIndisponivel() {
        assertThatThrownBy(() -> cliente.get("/indisponivel", Item.class))
                .isInstanceOf(ServidorIndisponivelException.class);
        assertThat(sinais).containsExactly("não respondeu");
    }

    private ClienteApi clientePara(URI endereco) {
        return new ClienteApi(
                endereco,
                JsonMapper.builder().build(),
                () -> Map.of("X-Teste", "autenticado"),
                new ObservadorDeConexao() {
                    @Override
                    public void servidorRespondeu() {
                        sinais.add("respondeu");
                    }

                    @Override
                    public void servidorNaoRespondeu(Throwable causa) {
                        sinais.add("não respondeu");
                    }
                });
    }

    private void responder(HttpExchange troca, int status, String tipo, String corpo) throws IOException {
        recebidas.add(troca);
        troca.getRequestBody().readAllBytes();
        byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().add("Content-Type", tipo);
        troca.sendResponseHeaders(status, bytes.length);
        troca.getResponseBody().write(bytes);
        troca.close();
    }
}
