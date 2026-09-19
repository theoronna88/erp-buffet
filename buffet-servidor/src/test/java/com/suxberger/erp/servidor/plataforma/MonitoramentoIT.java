package com.suxberger.erp.servidor.plataforma;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Backup atrasado aparece no health como WARNING, mas o servidor continua respondendo 200 (os terminais seguem). */
@TesteDeIntegracao
@TestPropertySource(properties = "buffet.backup.pasta=" + MonitoramentoIT.PASTA)
class MonitoramentoIT {

    static final String PASTA = "target/backup-de-teste";

    @LocalServerPort
    private int porta;

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void backupAtrasadoAvisaSemDerrubar() throws Exception {
        Path pasta = Files.createDirectories(Path.of(PASTA));
        Path dump = Files.writeString(pasta.resolve("buffet-20260101-2330.dump"), "x");

        Files.setLastModifiedTime(dump, FileTime.from(Instant.now().minus(Duration.ofHours(30))));
        HttpResponse<String> atrasado = saude();
        assertThat(atrasado.statusCode()).isEqualTo(200);
        JsonNode corpo = json.readTree(atrasado.body());
        assertThat(corpo.path("status").asString()).isEqualTo("WARNING");
        assertThat(corpo.path("components").path("backup").path("status").asString())
                .isEqualTo("WARNING");
        assertThat(corpo.path("components").path("db").path("status").asString())
                .isEqualTo("UP");

        Files.setLastModifiedTime(dump, FileTime.from(Instant.now().minus(Duration.ofHours(2))));
        JsonNode emDia = json.readTree(saude().body());
        assertThat(emDia.path("components").path("backup").path("status").asString())
                .isEqualTo("UP");
        assertThat(emDia.path("components").path("licenca").path("detalhes").isMissingNode())
                .isTrue();
    }

    private HttpResponse<String> saude() throws Exception {
        return HttpClient.newHttpClient()
                .send(
                        HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/actuator/health"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
    }
}
