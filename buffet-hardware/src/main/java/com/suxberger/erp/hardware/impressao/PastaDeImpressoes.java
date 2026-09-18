package com.suxberger.erp.hardware.impressao;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

/** Pasta de uma impressora simulada: {@code impressoes/<nome-da-impressora>/}. */
final class PastaDeImpressoes {

    private static final DateTimeFormatter CARIMBO = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final AtomicInteger SEQUENCIA = new AtomicInteger();

    private PastaDeImpressoes() {}

    static Path de(Path raiz, String nomeDaImpressora) throws IOException {
        return Files.createDirectories(raiz.resolve(seguro(nomeDaImpressora)));
    }

    static String novoArquivo(String nome, String extensao) {
        return LocalDateTime.now().format(CARIMBO) + "-" + SEQUENCIA.incrementAndGet() + "-" + seguro(nome) + extensao;
    }

    /** Nome de arquivo sem acentos nem caracteres especiais. */
    static String seguro(String nome) {
        return Normalizer.normalize(nome, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9._-]+", "-")
                .replaceAll("(^-+|-+$)", "")
                .toLowerCase();
    }
}
