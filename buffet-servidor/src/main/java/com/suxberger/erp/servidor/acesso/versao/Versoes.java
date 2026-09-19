package com.suxberger.erp.servidor.acesso.versao;

import com.suxberger.erp.contrato.api.VersaoDoSistema;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Component;

/**
 * Versão do servidor (do build) e o instalador do terminal publicado pelo instalador do servidor na pasta de
 * atualizações ({@code ErpBuffet-Terminal-<versão>.exe}).
 */
@Component
public class Versoes {

    private static final Pattern INSTALADOR = Pattern.compile("ErpBuffet-Terminal-(.+)\\.exe");

    private final String servidor;
    private final String pasta;

    Versoes(ObjectProvider<BuildProperties> build, @Value("${buffet.atualizacoes.pasta:}") String pasta) {
        this.servidor = Optional.ofNullable(build.getIfAvailable())
                .map(BuildProperties::getVersion)
                .orElse(VersaoDoSistema.DESENVOLVIMENTO);
        this.pasta = pasta;
    }

    public VersaoDoSistema atual() {
        Optional<Path> instalador = instaladorDoTerminal();
        return new VersaoDoSistema(
                servidor,
                instalador.map(p -> p.getFileName().toString()).orElse(null),
                instalador.map(Versoes::versaoDoArquivo).orElse(null));
    }

    /** O instalador do terminal mais novo da pasta de atualizações. */
    public Optional<Path> instaladorDoTerminal() {
        if (pasta.isBlank() || !Files.isDirectory(Path.of(pasta))) {
            return Optional.empty();
        }
        try (Stream<Path> arquivos = Files.list(Path.of(pasta))) {
            return arquivos.filter(
                            p -> INSTALADOR.matcher(p.getFileName().toString()).matches())
                    .max(Comparator.comparing(p -> p.toFile().lastModified()));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private static String versaoDoArquivo(Path arquivo) {
        Matcher m = INSTALADOR.matcher(arquivo.getFileName().toString());
        return m.matches() ? m.group(1) : null;
    }
}
