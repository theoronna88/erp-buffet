package com.suxberger.erp.servidor.suporte;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

/** Cliente HTTP mínimo para testes de integração contra o servidor em porta aleatória. */
public class ClienteHttp {

    private final HttpClient http = HttpClient.newHttpClient();
    private final String base;

    public ClienteHttp(int porta) {
        this.base = "http://localhost:" + porta;
    }

    public HttpResponse<String> get(String caminho, Map<String, String> cabecalhos) {
        return enviar(construtor(caminho, cabecalhos).GET().build());
    }

    public HttpResponse<String> get(String caminho) {
        return get(caminho, Map.of());
    }

    public HttpResponse<String> post(String caminho, String json, Map<String, String> cabecalhos) {
        return enviar(construtor(caminho, cabecalhos)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build());
    }

    public HttpResponse<String> put(String caminho, String json, Map<String, String> cabecalhos) {
        return enviar(construtor(caminho, cabecalhos)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build());
    }

    public HttpResponse<String> delete(String caminho, Map<String, String> cabecalhos) {
        return enviar(construtor(caminho, cabecalhos).DELETE().build());
    }

    private HttpRequest.Builder construtor(String caminho, Map<String, String> cabecalhos) {
        HttpRequest.Builder construtor = HttpRequest.newBuilder(URI.create(base + caminho));
        cabecalhos.forEach(construtor::header);
        return construtor;
    }

    private HttpResponse<String> enviar(HttpRequest requisicao) {
        try {
            return http.send(requisicao, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
