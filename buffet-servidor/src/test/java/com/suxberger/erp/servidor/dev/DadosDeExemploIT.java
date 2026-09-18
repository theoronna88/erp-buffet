package com.suxberger.erp.servidor.dev;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.ConfiguracaoDoTerminal;
import com.suxberger.erp.contrato.acesso.Sessao;
import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.contrato.hardware.TipoBalanca;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

@TesteDeIntegracao
@ActiveProfiles("dev")
class DadosDeExemploIT {

    private static final TerminalDeTeste BALANCA = new TerminalDeTeste(
            UUID.fromString("01920000-0000-7000-8000-0000000000d1"), "dev-chave-terminal-1", Optional.empty());

    @LocalServerPort
    private int porta;

    @Autowired
    private List<ApplicationRunner> semeadores;

    @Autowired
    private JdbcClient jdbc;

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void terminalDeDesenvolvimentoEntraSemPareamentoComBalancaSimulada() {
        ClienteHttp cliente = new ClienteHttp(porta);

        ConfiguracaoDoTerminal eu = json.readValue(
                cliente.get("/api/v1/terminais/eu", BALANCA.cabecalhos()).body(), ConfiguracaoDoTerminal.class);

        assertThat(eu.nome()).isEqualTo("Balança");
        assertThat(eu.telaInicial()).isEqualTo(TelaInicial.BALANCA);
        assertThat(eu.configuracao().balanca().tipo()).isEqualTo(TipoBalanca.SIMULADA);
        assertThat(eu.impressoras()).hasSize(1);
    }

    @Test
    void pinsConhecidosDoPerfilDevEntram() {
        HttpResponse<String> resposta =
                new ClienteHttp(porta).post("/api/v1/sessoes", "{\"pin\":\"1111\"}", BALANCA.cabecalhos());

        assertThat(resposta.statusCode()).isEqualTo(201);
        assertThat(json.readValue(resposta.body(), Sessao.class).operador().nome())
                .contains("Balança");
    }

    @Test
    void rodarDeNovoNaoDuplicaNada() throws Exception {
        long antes = contar();
        ApplicationArguments argumentos = new DefaultApplicationArguments();
        for (ApplicationRunner semeador : semeadores) {
            semeador.run(argumentos);
        }

        assertThat(contar()).isEqualTo(antes);
    }

    private long contar() {
        return jdbc.sql("""
                        SELECT (SELECT count(*) FROM acesso_operador) + (SELECT count(*) FROM acesso_terminal)
                             + (SELECT count(*) FROM acesso_impressora) + (SELECT count(*) FROM catalogo_produto)
                        """).query(Long.class).single();
    }
}
