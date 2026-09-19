package com.suxberger.erp.instalador;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;

/** Cópia de pastas e gravação de arquivos de texto. */
public final class Arquivos {

    /** Scripts {@code .cmd} são lidos pelo {@code cmd.exe} na página de código do Windows. */
    public static final Charset WINDOWS = Charset.forName("windows-1252");

    private Arquivos() {}

    public static void copiarPasta(Path origem, Path destino) {
        try {
            Files.walkFileTree(origem, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path pasta, BasicFileAttributes atributos) throws IOException {
                    Files.createDirectories(
                            destino.resolve(origem.relativize(pasta).toString()));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path arquivo, BasicFileAttributes atributos) throws IOException {
                    Files.copy(
                            arquivo,
                            destino.resolve(origem.relativize(arquivo).toString()),
                            StandardCopyOption.REPLACE_EXISTING);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new FalhaNaInstalacao(
                    "Não foi possível copiar " + origem + " para " + destino + ": " + e.getMessage(), e);
        }
    }

    public static void gravar(Path arquivo, String conteudo) {
        gravar(arquivo, conteudo, StandardCharsets.UTF_8);
    }

    public static void gravar(Path arquivo, String conteudo, Charset codificacao) {
        try {
            Files.createDirectories(arquivo.getParent());
            Files.writeString(arquivo, conteudo, codificacao);
        } catch (IOException e) {
            throw new FalhaNaInstalacao("Não foi possível gravar " + arquivo + ": " + e.getMessage(), e);
        }
    }

    public static String ler(Path arquivo) {
        try {
            return Files.readString(arquivo);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void criarPasta(Path pasta) {
        try {
            Files.createDirectories(pasta);
        } catch (IOException e) {
            throw new FalhaNaInstalacao("Não foi possível criar a pasta " + pasta + ": " + e.getMessage(), e);
        }
    }

    public static void apagar(Path arquivo) {
        try {
            Files.deleteIfExists(arquivo);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Deixa o arquivo legível só pelo sistema (SYSTEM) e pelos administradores. SIDs em vez de nomes: os nomes mudam
     * com o idioma do Windows.
     */
    public static void protegerSegredo(Contexto contexto, Path arquivo) {
        contexto.exigir(
                "Não foi possível proteger " + arquivo.getFileName(),
                "icacls",
                arquivo.toString(),
                "/inheritance:r",
                "/grant:r",
                "*S-1-5-18:F",
                "*S-1-5-32-544:F");
    }
}
