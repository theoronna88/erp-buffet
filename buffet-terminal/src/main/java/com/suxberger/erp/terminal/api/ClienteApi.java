package com.suxberger.erp.terminal.api;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cliente REST do servidor ({@code /api/v1}). Chamadas bloqueantes: nunca use na thread do JavaFX (seção 11.3 do
 * plano).
 *
 * <p>Falha de rede vira {@link ServidorIndisponivelException}; resposta de erro vira {@link ErroApiException}.
 * Escritas levam uma chave de idempotência gerada pela tela uma vez por intenção do operador: repetir a chamada
 * com a mesma chave depois de uma queda nunca duplica o lançamento.
 */
public class ClienteApi {

    private static final Duration TIMEOUT_CONEXAO = Duration.ofSeconds(2);
    private static final Duration TIMEOUT_RESPOSTA = Duration.ofSeconds(10);
    private static final List<Integer> STATUS_DE_INDISPONIBILIDADE = List.of(502, 503, 504);

    private final URI servidor;
    private final HttpClient http;
    private final JsonMapper json;
    private final Supplier<Map<String, String>> cabecalhosDeAutenticacao;
    private final ObservadorDeConexao observador;

    public ClienteApi(
            URI servidor,
            JsonMapper json,
            Supplier<Map<String, String>> cabecalhosDeAutenticacao,
            ObservadorDeConexao observador) {
        this.servidor = servidor;
        this.http = HttpClient.newBuilder().connectTimeout(TIMEOUT_CONEXAO).build();
        this.json = json;
        this.cabecalhosDeAutenticacao = cabecalhosDeAutenticacao;
        this.observador = observador;
    }

    public URI servidor() {
        return servidor;
    }

    /** {@code true} se o servidor está no ar ({@code /actuator/health}). */
    public boolean saudavel() {
        // Sem credenciais: o health é público, e um terminal revogado precisa distinguir "servidor fora do ar"
        // de "terminal recusado" (que o servidor responde com 401 a qualquer requisição com credenciais inválidas).
        HttpResponse<String> resposta = enviar(HttpRequest.newBuilder(servidor.resolve("/actuator/health"))
                .timeout(TIMEOUT_RESPOSTA)
                .GET()
                .build());
        return resposta.statusCode() == 200;
    }

    public <T> T get(String caminho, Class<T> tipo) {
        return ler(enviar(requisicao(caminho).GET().build()), json.constructType(tipo));
    }

    public <T> T get(String caminho, TypeReference<T> tipo) {
        return ler(enviar(requisicao(caminho).GET().build()), json.constructType(tipo));
    }

    public <T> T post(String caminho, Object corpo, Class<T> tipo, UUID chaveIdempotencia) {
        return ler(
                enviar(comCorpo(requisicao(caminho), chaveIdempotencia)
                        .POST(corpo(corpo))
                        .build()),
                json.constructType(tipo));
    }

    /** POST sem chave de idempotência, para ações que não criam nada (login, por exemplo). */
    public <T> T post(String caminho, Object corpo, Class<T> tipo) {
        return ler(
                enviar(requisicao(caminho)
                        .header("Content-Type", "application/json")
                        .POST(corpo(corpo))
                        .build()),
                json.constructType(tipo));
    }

    /**
     * POST com cabeçalhos extras (ex.: {@code X-Autorizador-Pin} numa ação que exige autorização de gerente) e chave
     * de idempotência opcional.
     */
    public <T> T post(
            String caminho,
            Object corpo,
            Class<T> tipo,
            Optional<UUID> chaveIdempotencia,
            Map<String, String> cabecalhosExtras) {
        HttpRequest.Builder construtor = requisicao(caminho).header("Content-Type", "application/json");
        chaveIdempotencia.ifPresent(c -> construtor.header(Cabecalhos.IDEMPOTENCY_KEY, c.toString()));
        cabecalhosExtras.forEach(construtor::header);
        return ler(enviar(construtor.POST(corpo(corpo)).build()), json.constructType(tipo));
    }

    public <T> T delete(String caminho, Class<T> tipo) {
        return ler(enviar(requisicao(caminho).DELETE().build()), json.constructType(tipo));
    }

    public <T> T put(String caminho, Object corpo, Class<T> tipo) {
        return ler(
                enviar(requisicao(caminho)
                        .header("Content-Type", "application/json")
                        .PUT(corpo(corpo))
                        .build()),
                json.constructType(tipo));
    }

    public void delete(String caminho) {
        ler(enviar(requisicao(caminho).DELETE().build()), json.constructType(Void.class));
    }

    private HttpRequest.Builder requisicao(String caminho) {
        HttpRequest.Builder construtor = HttpRequest.newBuilder(servidor.resolve(caminho))
                .timeout(TIMEOUT_RESPOSTA)
                .header("Accept", "application/json, application/problem+json");
        cabecalhosDeAutenticacao.get().forEach(construtor::header);
        return construtor;
    }

    private static HttpRequest.Builder comCorpo(HttpRequest.Builder construtor, UUID chaveIdempotencia) {
        return construtor
                .header("Content-Type", "application/json")
                .header(Cabecalhos.IDEMPOTENCY_KEY, chaveIdempotencia.toString());
    }

    private HttpRequest.BodyPublisher corpo(Object corpo) {
        return corpo == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(corpo));
    }

    private HttpResponse<String> enviar(HttpRequest requisicao) {
        HttpResponse<String> resposta;
        try {
            resposta = http.send(requisicao, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            observador.servidorNaoRespondeu(e);
            throw new ServidorIndisponivelException("Servidor não respondeu: " + requisicao.uri(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServidorIndisponivelException("Chamada interrompida: " + requisicao.uri(), e);
        }
        if (STATUS_DE_INDISPONIBILIDADE.contains(resposta.statusCode())) {
            ServidorIndisponivelException erro = new ServidorIndisponivelException(
                    "Servidor indisponível (" + resposta.statusCode() + "): " + requisicao.uri(), null);
            observador.servidorNaoRespondeu(erro);
            throw erro;
        }
        observador.servidorRespondeu();
        return resposta;
    }

    private <T> T ler(HttpResponse<String> resposta, JavaType tipo) {
        if (resposta.statusCode() >= 400) {
            throw new ErroApiException(problema(resposta));
        }
        if (tipo.getRawClass() == Void.class || resposta.body().isBlank()) {
            return null;
        }
        return json.readValue(resposta.body(), tipo);
    }

    private ProblemaApi problema(HttpResponse<String> resposta) {
        try {
            return json.readValue(resposta.body(), ProblemaApi.class);
        } catch (JacksonException e) {
            // Resposta de erro fora do padrão (proxy, página de erro): monta um problema genérico.
            return new ProblemaApi(
                    null,
                    null,
                    resposta.statusCode(),
                    resposta.body(),
                    null,
                    CodigoErro.paraStatus(resposta.statusCode()).name(),
                    List.of());
        }
    }
}
