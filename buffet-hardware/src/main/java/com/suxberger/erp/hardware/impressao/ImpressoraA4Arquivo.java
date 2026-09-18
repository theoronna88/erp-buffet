package com.suxberger.erp.hardware.impressao;

import com.suxberger.erp.hardware.ErroDeHardware;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Impressora A4 simulada: grava o PDF em {@code impressoes/<nome-da-impressora>/}. */
public class ImpressoraA4Arquivo implements ImpressoraA4 {

    private static final Logger log = LoggerFactory.getLogger(ImpressoraA4Arquivo.class);

    private final Path raiz;
    private final String nome;

    public ImpressoraA4Arquivo(Path raiz, String nome) {
        this.raiz = raiz;
        this.nome = nome;
    }

    @Override
    public void imprimirPdf(String nomeDoDocumento, byte[] pdf) {
        try {
            Path arquivo =
                    PastaDeImpressoes.de(raiz, nome).resolve(PastaDeImpressoes.novoArquivo(nomeDoDocumento, ".pdf"));
            Files.write(arquivo, pdf);
            log.info("Impressão A4 simulada em \"{}\": {}", nome, arquivo);
        } catch (IOException e) {
            throw new ErroDeHardware("Falha ao gravar a impressão A4 simulada de " + nome, e);
        }
    }
}
