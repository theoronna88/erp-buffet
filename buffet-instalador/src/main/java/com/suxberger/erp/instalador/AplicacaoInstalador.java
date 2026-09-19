package com.suxberger.erp.instalador;

import atlantafx.base.theme.PrimerLight;
import com.suxberger.erp.instalador.ui.AssistenteViewModel;
import com.suxberger.erp.instalador.ui.TelaAssistente;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Janela do assistente. Os parâmetros ({@code --simulacao}, {@code --pacote=}) chegam do {@link Principal}. */
public class AplicacaoInstalador extends Application {

    @Override
    public void start(Stage janela) {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        Configuracao configuracao = Configuracao.dos(getParameters().getRaw());
        Path log = configuracao.pastas().dados().resolve("instalador.log");

        AssistenteViewModel[] modelo = new AssistenteViewModel[1];
        modelo[0] = new AssistenteViewModel(
                configuracao.pastas(),
                respostas -> new Contexto(
                        respostas,
                        configuracao.pastas(),
                        configuracao.pacote(),
                        configuracao.simulacao() ? new ExecutorSimulado() : new ExecutorDoSistema(),
                        configuracao.simulacao() ? (limite, pronto) -> true : Contexto.esperaReal(),
                        linha -> {
                            modelo[0].registrar(linha);
                            gravar(log, linha);
                        },
                        configuracao.simulacao()),
                configuracao.versao(),
                Executors.newVirtualThreadPerTaskExecutor(),
                Platform::runLater,
                com.suxberger.erp.licenca.Chaves.publicaDaEmpresa(),
                java.time.Clock.systemDefaultZone());

        janela.setTitle((configuracao.simulacao() ? "[SIMULAÇÃO] " : "") + "Instalador do servidor ERP Buffet");
        janela.setScene(new Scene((javafx.scene.Parent) new TelaAssistente(modelo[0]).raiz(), 760, 620));
        janela.show();
        if (configuracao.simulacao()) {
            modelo[0].registrar("Modo simulação: nada é executado; arquivos em "
                    + configuracao.pastas().dados().getParent());
        }
    }

    private static synchronized void gravar(Path log, String linha) {
        try {
            Files.createDirectories(log.getParent());
            Files.writeString(
                    log,
                    LocalDateTime.now().withNano(0) + "  " + linha + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
