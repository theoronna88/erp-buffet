package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Arquivos;
import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.Passo;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.stream.Stream;

/**
 * Publica o instalador do terminal que vem no pacote na pasta de atualizações do servidor: os terminais com versão
 * antiga o baixam e se atualizam sozinhos. Garante {@code buffet.atualizacoes.pasta} na configuração (instalações
 * anteriores não tinham).
 */
public class PublicarInstaladorDoTerminal implements Passo {

    static final String PROPRIEDADE = "buffet.atualizacoes.pasta";

    @Override
    public String nome() {
        return "Publicar a atualização dos terminais";
    }

    @Override
    public void executar(Contexto contexto) throws IOException {
        Path origem = contexto.pacote().resolve("terminal");
        List<Path> instaladores;
        try (Stream<Path> arquivos = Files.isDirectory(origem) ? Files.list(origem) : Stream.empty()) {
            instaladores = arquivos.filter(p -> p.getFileName().toString().startsWith("ErpBuffet-Terminal-"))
                    .toList();
        }
        Path destino = contexto.pastas().atualizacoes();
        Arquivos.criarPasta(destino);
        if (instaladores.isEmpty()) {
            contexto.registrar("O pacote não traz instalador do terminal; nada a publicar.");
        } else {
            try (Stream<Path> antigos = Files.list(destino)) {
                for (Path antigo : antigos.toList()) {
                    Files.deleteIfExists(antigo);
                }
            }
            for (Path instalador : instaladores) {
                Files.copy(instalador, destino.resolve(instalador.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                contexto.registrar("Atualização dos terminais publicada: " + instalador.getFileName());
            }
        }
        Path configuracao = contexto.pastas().arquivoDeConfiguracao();
        if (Files.exists(configuracao) && !Files.readString(configuracao).contains(PROPRIEDADE + "=")) {
            Files.writeString(
                    configuracao,
                    PROPRIEDADE + "=" + destino.toString().replace('\\', '/') + "\n",
                    StandardCharsets.UTF_8,
                    StandardOpenOption.APPEND);
        }
    }
}
