package com.suxberger.erp.servidor.acesso.licenca;

import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Na subida, instala a licença do arquivo indicado em {@code buffet.licenca.arquivo} (gravado pelo instalador), se ela
 * ainda não estiver instalada. Arquivo inválido não impede o servidor de subir: fica registrado no log.
 */
@Component
class LicencaDoArquivo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LicencaDoArquivo.class);

    private final ServicoDeLicenca licencas;
    private final String arquivo;

    LicencaDoArquivo(ServicoDeLicenca licencas, @Value("${buffet.licenca.arquivo:}") String arquivo) {
        this.licencas = licencas;
        this.arquivo = arquivo;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        if (arquivo.isBlank() || !Files.exists(Path.of(arquivo))) {
            return;
        }
        try {
            licencas.instalar(Files.readString(Path.of(arquivo)), Optional.empty());
            log.info(
                    "Licença do arquivo {} instalada: {}",
                    arquivo,
                    licencas.situacao().estado());
        } catch (IOException | ErroNegocioException e) {
            log.warn("Licença do arquivo {} não instalada: {}", arquivo, e.getMessage());
        }
    }
}
