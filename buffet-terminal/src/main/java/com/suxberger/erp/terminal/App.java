package com.suxberger.erp.terminal;

import atlantafx.base.theme.PrimerLight;
import com.suxberger.erp.terminal.api.ClienteApi;
import com.suxberger.erp.terminal.api.ObservadorDeConexao;
import com.suxberger.erp.terminal.config.ArquivoDeConfiguracao;
import com.suxberger.erp.terminal.config.ConfiguracaoTerminal;
import com.suxberger.erp.terminal.navegacao.JanelaPrincipal;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

/** Aplicativo do terminal: composição das dependências (injeção manual, sem Spring) e janela principal. */
public class App extends Application {

    private static final Logger log = LoggerFactory.getLogger(App.class);

    private final ExecutorService tarefas = Executors.newVirtualThreadPerTaskExecutor();

    @Override
    public void start(Stage palco) {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        JanelaPrincipal janela = new JanelaPrincipal();
        Scene cena = new Scene(janela.raiz(), 1024, 700);
        cena.getStylesheets().add(App.class.getResource("estilo.css").toExternalForm());
        palco.setTitle("ERP Buffet");
        palco.setScene(cena);
        palco.show();

        Path arquivo = ArquivoDeConfiguracao.caminho(getParameters().getRaw().toArray(String[]::new));
        Optional<ConfiguracaoTerminal> configuracao;
        try {
            configuracao = ArquivoDeConfiguracao.ler(arquivo);
        } catch (Exception e) {
            log.error("Configuração inválida em {}", arquivo, e);
            janela.mostrarMensagem("Configuração inválida em " + arquivo + ": " + e.getMessage());
            return;
        }
        if (configuracao.isEmpty()) {
            janela.mostrarMensagem("Configuração não encontrada em " + arquivo);
            return;
        }

        JsonMapper json = JsonMapper.builder().build();
        ClienteApi api = new ClienteApi(configuracao.get().servidor(), json, Map::of, ObservadorDeConexao.NENHUM);
        janela.mostrarNomeTerminal(configuracao.get().servidor().toString());
        janela.mostrarMensagem("Conectando a " + api.servidor() + "…");
        tarefas.submit(() -> {
            boolean conectado;
            try {
                conectado = api.saudavel();
            } catch (RuntimeException e) {
                conectado = false;
            }
            log.info("Servidor {}: {}", api.servidor(), conectado ? "conectado" : "indisponível");
            boolean resultado = conectado;
            Platform.runLater(() -> {
                janela.conectadoProperty().set(resultado);
                janela.mostrarMensagem(resultado ? "Conectado ao servidor." : "Servidor indisponível.");
            });
        });
    }

    @Override
    public void stop() {
        tarefas.shutdownNow();
    }
}
