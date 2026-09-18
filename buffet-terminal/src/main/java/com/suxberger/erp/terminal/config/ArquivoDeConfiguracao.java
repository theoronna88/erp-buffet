package com.suxberger.erp.terminal.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;

/**
 * Lê e grava o {@code terminal.properties}. Por padrão fica em {@code %PROGRAMDATA%\ErpBuffet} no Windows e em
 * {@code ~/.erp-buffet} nos outros sistemas; {@code --config=caminho} escolhe outro arquivo (várias instâncias na
 * mesma máquina em desenvolvimento).
 */
public final class ArquivoDeConfiguracao {

    static final String SERVIDOR_URL = "servidor.url";
    static final String TERMINAL_ID = "terminal.id";
    static final String TERMINAL_CHAVE = "terminal.chave";

    private ArquivoDeConfiguracao() {}

    /** Caminho do arquivo a partir dos argumentos da linha de comando. */
    public static Path caminho(String[] argumentos) {
        for (String argumento : argumentos) {
            if (argumento.startsWith("--config=")) {
                return Path.of(argumento.substring("--config=".length())).toAbsolutePath();
            }
        }
        return pastaDeDados().resolve("terminal.properties");
    }

    /** Pasta de dados do terminal: configuração e logs. */
    public static Path pastaDeDados() {
        String programData = System.getenv("PROGRAMDATA");
        if (programData != null && System.getProperty("os.name", "").startsWith("Windows")) {
            return Path.of(programData, "ErpBuffet");
        }
        return Path.of(System.getProperty("user.home"), ".erp-buffet");
    }

    /** Vazio se o arquivo não existe (primeiro uso: pareamento). */
    public static Optional<ConfiguracaoTerminal> ler(Path arquivo) throws IOException {
        if (!Files.exists(arquivo)) {
            return Optional.empty();
        }
        Properties propriedades = new Properties();
        try (Reader leitor = Files.newBufferedReader(arquivo, StandardCharsets.UTF_8)) {
            propriedades.load(leitor);
        }
        String servidor = propriedades.getProperty(SERVIDOR_URL, "").trim();
        if (servidor.isEmpty()) {
            throw new IOException("Falta " + SERVIDOR_URL + " em " + arquivo);
        }
        String id = propriedades.getProperty(TERMINAL_ID, "").trim();
        String chave = propriedades.getProperty(TERMINAL_CHAVE, "").trim();
        Optional<ConfiguracaoTerminal.Identidade> identidade = id.isEmpty() || chave.isEmpty()
                ? Optional.empty()
                : Optional.of(new ConfiguracaoTerminal.Identidade(UUID.fromString(id), chave));
        return Optional.of(new ConfiguracaoTerminal(arquivo, URI.create(servidor), identidade));
    }

    public static void gravar(ConfiguracaoTerminal configuracao) throws IOException {
        Properties propriedades = new Properties();
        propriedades.setProperty(SERVIDOR_URL, configuracao.servidor().toString());
        configuracao.identidade().ifPresent(identidade -> {
            propriedades.setProperty(TERMINAL_ID, identidade.terminalId().toString());
            propriedades.setProperty(TERMINAL_CHAVE, identidade.chave());
        });
        Files.createDirectories(configuracao.arquivo().toAbsolutePath().getParent());
        try (Writer escritor = Files.newBufferedWriter(configuracao.arquivo(), StandardCharsets.UTF_8)) {
            propriedades.store(escritor, "ERP Buffet - gravado pelo aplicativo no pareamento; não edite");
        }
    }
}
