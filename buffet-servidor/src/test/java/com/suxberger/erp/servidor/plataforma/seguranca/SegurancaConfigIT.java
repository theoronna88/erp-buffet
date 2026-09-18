package com.suxberger.erp.servidor.plataforma.seguranca;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.servidor.TestcontainersConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.json.JsonMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SegurancaConfigIT {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int porta;

    @Test
    void healthEhPublicoEResponde() throws Exception {
        HttpResponse<String> resposta = get("/actuator/health");

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(resposta.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void restoDaApiEhNegadoSemAutenticacaoComProblemDetails() throws Exception {
        HttpResponse<String> resposta = get("/api/v1/qualquer-coisa");

        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(resposta.headers().firstValue("Content-Type")).hasValue("application/problem+json");
        ProblemaApi problema = JsonMapper.builder().build().readValue(resposta.body(), ProblemaApi.class);
        assertThat(problema.codigo()).isEqualTo("NAO_AUTENTICADO");
        assertThat(problema.instance()).isEqualTo("/api/v1/qualquer-coisa");
    }

    private HttpResponse<String> get(String caminho) throws Exception {
        HttpRequest requisicao = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
                .build();
        return http.send(requisicao, HttpResponse.BodyHandlers.ofString());
    }
}
