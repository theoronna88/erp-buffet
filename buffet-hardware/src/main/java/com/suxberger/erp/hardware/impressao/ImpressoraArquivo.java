package com.suxberger.erp.hardware.impressao;

import com.suxberger.erp.hardware.ErroDeHardware;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Térmica simulada: grava cada documento como texto em {@code impressoes/<nome-da-impressora>/} e a abertura da
 * gaveta em {@code gaveta.log} na mesma pasta. Várias máquinas usando a mesma impressora de rede gravam na mesma
 * pasta, o que mostra para onde cada PDV imprimiu.
 */
public class ImpressoraArquivo implements Impressora {

    private static final Logger log = LoggerFactory.getLogger(ImpressoraArquivo.class);

    private final Path raiz;
    private final String nome;
    private final int colunas;

    public ImpressoraArquivo(Path raiz, String nome, int colunas) {
        this.raiz = raiz;
        this.nome = nome;
        this.colunas = colunas;
    }

    @Override
    public void imprimir(DocumentoImpressao documento) {
        try {
            Path arquivo =
                    PastaDeImpressoes.de(raiz, nome).resolve(PastaDeImpressoes.novoArquivo(documento.titulo(), ".txt"));
            Files.writeString(arquivo, RenderizadorTexto.renderizar(documento, colunas), StandardCharsets.UTF_8);
            log.info("Impressão simulada em \"{}\": {}", nome, arquivo);
        } catch (IOException e) {
            throw new ErroDeHardware("Falha ao gravar a impressão simulada de " + nome, e);
        }
    }

    @Override
    public void abrirGaveta() {
        try {
            Path registro = PastaDeImpressoes.de(raiz, nome).resolve("gaveta.log");
            Files.writeString(
                    registro,
                    LocalDateTime.now() + " gaveta aberta\n",
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
            log.info("Gaveta simulada aberta em \"{}\"", nome);
        } catch (IOException e) {
            throw new ErroDeHardware("Falha ao registrar a gaveta simulada de " + nome, e);
        }
    }
}
