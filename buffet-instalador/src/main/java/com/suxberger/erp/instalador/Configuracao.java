package com.suxberger.erp.instalador;

import java.nio.file.Path;
import java.util.List;

/**
 * Como o instalador está rodando. No Windows, instala de verdade, com o pacote na pasta {@code pacote} ao lado do
 * executável. Fora dele (ou com {@code --simulacao}), simula numa pasta do usuário.
 */
public record Configuracao(Pastas pastas, Path pacote, boolean simulacao, String versao) {

    public static Configuracao dos(List<String> argumentos) {
        boolean windows = System.getProperty("os.name", "").toLowerCase().startsWith("windows");
        boolean simulacao = !windows || argumentos.contains("--simulacao");
        Path pacote = argumentos.stream()
                .filter(a -> a.startsWith("--pacote="))
                .map(a -> Path.of(a.substring("--pacote=".length())))
                .findFirst()
                .orElseGet(Configuracao::pacoteAoLadoDoExecutavel);
        String versao = java.util.Optional.ofNullable(
                        Configuracao.class.getPackage().getImplementationVersion())
                .orElse("desenvolvimento");
        if (simulacao) {
            Path base = Path.of(System.getProperty("user.home"), "erp-instalador-simulacao");
            return new Configuracao(Pastas.simuladas(base), base.resolve("pacote"), true, versao);
        }
        return new Configuracao(Pastas.doWindows(), pacote, false, versao);
    }

    /** O {@code jpackage} informa onde está o executável em {@code jpackage.app-path}. */
    private static Path pacoteAoLadoDoExecutavel() {
        String executavel = System.getProperty("jpackage.app-path");
        Path pasta = executavel == null
                ? Path.of("").toAbsolutePath()
                : Path.of(executavel).getParent();
        return pasta.resolve("pacote");
    }
}
