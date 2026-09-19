package com.suxberger.erp.servidor.acesso;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.api.VersaoDoSistema;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
@TestPropertySource(properties = "buffet.atualizacoes.pasta=" + VersaoIT.PASTA)
class VersaoIT {

    static final String PASTA = "target/atualizacoes-de-teste";

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void terminalConfereAVersaoEBaixaOInstaladorSemCredenciais() throws Exception {
        Files.createDirectories(Path.of(PASTA));
        Files.write(Path.of(PASTA, "ErpBuffet-Terminal-1.0.5.exe"), new byte[] {1, 2, 3});
        HttpClient http = HttpClient.newHttpClient();

        HttpResponse<String> versao = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/api/v1/versao"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        VersaoDoSistema sistema = json.readValue(versao.body(), VersaoDoSistema.class);
        assertThat(sistema.servidor()).startsWith("1.0.");
        assertThat(sistema.instaladorDoTerminal()).isEqualTo("ErpBuffet-Terminal-1.0.5.exe");
        assertThat(sistema.versaoDoInstalador()).isEqualTo("1.0.5");

        HttpResponse<byte[]> instalador = http.send(
                HttpRequest.newBuilder(
                                URI.create("http://localhost:" + porta + "/api/v1/versao/instalador-do-terminal"))
                        .build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(instalador.statusCode()).isEqualTo(200);
        assertThat(instalador.body()).containsExactly(1, 2, 3);
    }

    @Test
    void terminalDeOutraVersaoEhRecusadoComMensagem() {
        ClienteHttp cliente = new ClienteHttp(porta);
        TerminalDeTeste caixa = acessos.logado(acessos.novoOperador(CAIXA));

        HttpResponse<String> antiga = cliente.get("/api/v1/comandas/abertas", comVersao(caixa, "0.9.0"));
        assertThat(antiga.statusCode()).isEqualTo(426);
        ProblemaApi problema = json.readValue(antiga.body(), ProblemaApi.class);
        assertThat(problema.codigo()).isEqualTo("VERSAO_INCOMPATIVEL");
        assertThat(problema.detail()).contains("versão 0.9.0");

        assertThat(cliente.get("/api/v1/comandas/abertas", comVersao(caixa, "1.0.7"))
                        .statusCode())
                .isEqualTo(200);
        assertThat(cliente.get("/api/v1/comandas/abertas", comVersao(caixa, "dev"))
                        .statusCode())
                .isEqualTo(200);
        assertThat(cliente.get("/api/v1/comandas/abertas", caixa.cabecalhos()).statusCode())
                .isEqualTo(200);
    }

    @Test
    void regraDeCompatibilidade() {
        VersaoDoSistema servidor = new VersaoDoSistema("1.2.3", null, null);

        assertThat(servidor.aceita("1.2.0")).isTrue();
        assertThat(servidor.aceita("1.2.9-SNAPSHOT")).isTrue();
        assertThat(servidor.aceita("1.1.9")).isFalse();
        assertThat(servidor.aceita("2.2.3")).isFalse();
        assertThat(servidor.aceita("dev")).isTrue();
        assertThat(new VersaoDoSistema("dev", null, null).aceita("0.1.0")).isTrue();
    }

    private static Map<String, String> comVersao(TerminalDeTeste terminal, String versao) {
        return terminal.cabecalhosCom(Cabecalhos.VERSAO_APP, versao);
    }
}
