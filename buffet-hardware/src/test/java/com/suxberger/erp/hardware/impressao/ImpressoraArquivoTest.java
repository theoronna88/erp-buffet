package com.suxberger.erp.hardware.impressao;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImpressoraArquivoTest {

    @TempDir
    Path raiz;

    @Test
    void cadaImpressoraGravaNaSuaPasta() throws IOException {
        new ImpressoraArquivo(raiz, "Térmica Caixa", 48)
                .imprimir(DocumentoImpressao.novo("Comprovante 42").texto("olá").construir());
        new ImpressoraArquivo(raiz, "Térmica Caixa", 48)
                .imprimir(DocumentoImpressao.novo("Comprovante 43").texto("olá").construir());

        List<Path> arquivos = listar(raiz.resolve("termica-caixa"));
        assertThat(arquivos)
                .extracting(a -> a.getFileName().toString())
                .satisfiesExactly(
                        a -> assertThat(a).endsWith("-comprovante-42.txt"),
                        a -> assertThat(a).endsWith("-comprovante-43.txt"));
        assertThat(Files.readString(arquivos.getFirst())).isEqualTo("olá\n");
    }

    @Test
    void gavetaFicaRegistrada() throws IOException {
        ImpressoraArquivo impressora = new ImpressoraArquivo(raiz, "Térmica Caixa", 48);

        impressora.abrirGaveta();
        impressora.abrirGaveta();

        assertThat(Files.readAllLines(raiz.resolve("termica-caixa/gaveta.log"))).hasSize(2);
    }

    @Test
    void a4GravaOPdf() throws IOException {
        new ImpressoraA4Arquivo(raiz, "A4 Escritório").imprimirPdf("Relatório", new byte[] {'%', 'P', 'D', 'F'});

        List<Path> arquivos = listar(raiz.resolve("a4-escritorio"));
        assertThat(arquivos)
                .singleElement()
                .satisfies(a -> assertThat(a.toString()).endsWith("-relatorio.pdf"));
    }

    private static List<Path> listar(Path pasta) throws IOException {
        try (Stream<Path> arquivos = Files.list(pasta)) {
            return arquivos.sorted().toList();
        }
    }
}
