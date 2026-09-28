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
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

/**
 * Publica o instalador do terminal que vem no pacote na pasta de atualizações do servidor: os terminais com versão
 * antiga o baixam e se atualizam sozinhos. Garante {@code buffet.atualizacoes.pasta} na configuração (instalações
 * anteriores não tinham).
 *
 * <p>Não interrompe a atualização: se o instalador antigo não puder ser trocado (arquivo somente leitura, preso pelo
 * antivírus ou em execução), registra o aviso e segue, e o servidor volta a funcionar. Os terminais, nesse caso, são
 * atualizados à mão com o {@code .exe}.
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
            try {
                publicar(contexto, instaladores, destino);
            } catch (IOException e) {
                contexto.registrar("AVISO: a atualização dos terminais não foi publicada (" + e
                        + "). O servidor segue normalmente; instale o terminal novo à mão em cada máquina.");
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

    private static void publicar(Contexto contexto, List<Path> instaladores, Path destino) throws IOException {
        try (Stream<Path> antigos = Files.list(destino)) {
            for (Path antigo : antigos.toList()) {
                apagar(contexto, antigo);
            }
        }
        for (Path instalador : instaladores) {
            insistir(
                    contexto,
                    () -> Files.copy(
                            instalador,
                            destino.resolve(instalador.getFileName()),
                            StandardCopyOption.REPLACE_EXISTING));
            contexto.registrar("Atualização dos terminais publicada: " + instalador.getFileName());
        }
    }

    private static void apagar(Contexto contexto, Path arquivo) throws IOException {
        insistir(contexto, () -> {
            if (Files.exists(arquivo) && Files.getFileStore(arquivo).supportsFileAttributeView("dos")) {
                Files.setAttribute(arquivo, "dos:readonly", false);
            }
            Files.deleteIfExists(arquivo);
        });
    }

    private interface Operacao {
        void executar() throws IOException;
    }

    /**
     * O antivírus e o indexador do Windows às vezes seguram o {@code .exe} por alguns segundos (e um arquivo apagado
     * enquanto aberto por eles não deixa gravar outro com o mesmo nome); tenta de novo antes de desistir.
     */
    private static void insistir(Contexto contexto, Operacao operacao) throws IOException {
        IOException[] ultimoErro = {null};
        boolean feito = contexto.espera().ate(Duration.ofSeconds(15), () -> {
            try {
                operacao.executar();
                return true;
            } catch (IOException e) {
                ultimoErro[0] = e;
                return false;
            }
        });
        if (!feito) {
            throw ultimoErro[0];
        }
    }
}
