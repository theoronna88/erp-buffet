package com.suxberger.erp.instalador;

import java.nio.file.Path;

/**
 * Onde o servidor é instalado. Programas em {@code programa} (Arquivos de Programas); banco, configuração, logs e
 * backups em {@code dados} (ProgramData), que sobrevivem à atualização.
 */
public record Pastas(Path programa, Path dados) {

    /** Pastas padrão do Windows. */
    public static Pastas doWindows() {
        String programFiles = System.getenv().getOrDefault("ProgramFiles", "C:\\Program Files");
        String programData = System.getenv().getOrDefault("ProgramData", "C:\\ProgramData");
        return new Pastas(Path.of(programFiles, "ErpBuffet"), Path.of(programData, "ErpBuffet"));
    }

    /** Pastas de mentira dentro de {@code base}, para o modo simulação. */
    public static Pastas simuladas(Path base) {
        return new Pastas(base.resolve("Programa"), base.resolve("Dados"));
    }

    public Path pgsql() {
        return programa.resolve("pgsql");
    }

    public Path bin(String executavel) {
        return pgsql().resolve("bin").resolve(executavel + ".exe");
    }

    public Path servidor() {
        return programa.resolve("servidor");
    }

    public Path servico() {
        return servidor().resolve(Instalacao.SERVICO_SERVIDOR + ".exe");
    }

    public Path banco() {
        return dados.resolve("banco");
    }

    public Path configuracao() {
        return dados.resolve("servidor");
    }

    public Path arquivoDeConfiguracao() {
        return configuracao().resolve("servidor.properties");
    }

    /** Licença do restaurante, instalada pelo servidor na primeira subida. */
    public Path licenca() {
        return configuracao().resolve("licenca.lic");
    }

    /** Senha do banco para o backup ({@code PGPASSFILE}), protegida como a configuração. */
    public Path senhaDoBackup() {
        return configuracao().resolve("backup.pgpass");
    }

    public Path logs() {
        return configuracao().resolve("logs");
    }

    public Path backup() {
        return dados.resolve("backup");
    }

    /** Instaladores do terminal que o servidor oferece aos terminais desatualizados. */
    public Path atualizacoes() {
        return dados.resolve("atualizacoes");
    }

    public Path scripts() {
        return programa.resolve("scripts");
    }
}
