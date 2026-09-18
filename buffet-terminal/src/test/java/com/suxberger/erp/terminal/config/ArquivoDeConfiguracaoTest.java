package com.suxberger.erp.terminal.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArquivoDeConfiguracaoTest {

    @TempDir
    Path pasta;

    @Test
    void argumentoConfigEscolheOArquivo() {
        Path caminho = ArquivoDeConfiguracao.caminho(new String[] {"--config=/tmp/t1.properties"});

        assertThat(caminho).isEqualTo(Path.of("/tmp/t1.properties"));
    }

    @Test
    void semArgumentoUsaAPastaDeDados() {
        assertThat(ArquivoDeConfiguracao.caminho(new String[0]))
                .isEqualTo(ArquivoDeConfiguracao.pastaDeDados().resolve("terminal.properties"));
    }

    @Test
    void arquivoInexistenteSignificaPrimeiroUso() throws IOException {
        assertThat(ArquivoDeConfiguracao.ler(pasta.resolve("nao-existe.properties")))
                .isEmpty();
    }

    @Test
    void semIdentidadeAntesDoPareamento() throws IOException {
        Path arquivo = pasta.resolve("t.properties");
        Files.writeString(arquivo, "servidor.url=http://192.168.0.10:8080\n");

        ConfiguracaoTerminal configuracao = ArquivoDeConfiguracao.ler(arquivo).orElseThrow();

        assertThat(configuracao.servidor()).isEqualTo(URI.create("http://192.168.0.10:8080"));
        assertThat(configuracao.identidade()).isEmpty();
        assertThat(configuracao.enderecoWebSocket()).isEqualTo(URI.create("ws://192.168.0.10:8080/ws"));
    }

    @Test
    void gravaELeDeVoltaComIdentidade() throws IOException {
        UUID id = UUID.randomUUID();
        ConfiguracaoTerminal original = new ConfiguracaoTerminal(
                pasta.resolve("sub/t.properties"),
                URI.create("http://servidor:8080"),
                Optional.of(new ConfiguracaoTerminal.Identidade(id, "chave-secreta")));

        ArquivoDeConfiguracao.gravar(original);

        assertThat(ArquivoDeConfiguracao.ler(original.arquivo())).contains(original);
    }

    @Test
    void semEnderecoDoServidorEhErro() throws IOException {
        Path arquivo = pasta.resolve("t.properties");
        Files.writeString(arquivo, "terminal.id=x\n");

        assertThatThrownBy(() -> ArquivoDeConfiguracao.ler(arquivo)).hasMessageContaining("servidor.url");
    }
}
