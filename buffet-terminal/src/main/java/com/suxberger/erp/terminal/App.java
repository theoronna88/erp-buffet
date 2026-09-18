package com.suxberger.erp.terminal;

import atlantafx.base.theme.PrimerLight;
import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.terminal.api.ClienteApi;
import com.suxberger.erp.terminal.api.ClienteWs;
import com.suxberger.erp.terminal.conexao.ConectorServidor;
import com.suxberger.erp.terminal.conexao.EstadoConexao;
import com.suxberger.erp.terminal.conexao.MonitorConexao;
import com.suxberger.erp.terminal.config.ArquivoDeConfiguracao;
import com.suxberger.erp.terminal.config.ConfiguracaoTerminal;
import com.suxberger.erp.terminal.navegacao.JanelaPrincipal;
import com.suxberger.erp.terminal.telas.comum.TelaReconexao;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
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

    private final ScheduledExecutorService agendador = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "reconexao");
        thread.setDaemon(true);
        return thread;
    });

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
        conectar(configuracao.get(), janela);
    }

    private void conectar(ConfiguracaoTerminal configuracao, JanelaPrincipal janela) {
        JsonMapper json = JsonMapper.builder().build();
        MonitorConexao monitor = new MonitorConexao(
                (tarefa, atraso) -> agendador.schedule(tarefa, atraso.toMillis(), TimeUnit.MILLISECONDS),
                Platform::runLater);
        ClienteApi api = new ClienteApi(configuracao.servidor(), json, Map::of, monitor);
        ClienteWs ws = new ClienteWs(configuracao.enderecoWebSocket(), json, Map::of, new ClienteWs.Ouvinte() {
            @Override
            public void mensagem(MensagemWs mensagem) {
                log.debug("Notificação recebida: {}", mensagem.tipo());
            }

            @Override
            public void desconectado(Throwable causa) {
                monitor.perdeuConexao(causa);
            }
        });
        monitor.definirConector(new ConectorServidor(api, ws));

        TelaReconexao reconexao = new TelaReconexao(monitor);
        monitor.estadoProperty().addListener((obs, antes, agora) -> {
            if (agora == EstadoConexao.CONECTADO) {
                janela.desbloquear();
            } else {
                janela.bloquear(reconexao);
            }
        });
        janela.conectadoProperty().bind(monitor.estadoProperty().isEqualTo(EstadoConexao.CONECTADO));
        janela.mostrarNomeTerminal(configuracao.servidor().toString());
        janela.bloquear(reconexao);

        // Ao (re)conectar, o estado em memória é descartado e a tela recarregada do servidor.
        monitor.aoConectar(() -> janela.mostrarMensagem("Conectado ao servidor " + configuracao.servidor() + "."));
        monitor.iniciar();
    }

    @Override
    public void stop() {
        agendador.shutdownNow();
    }
}
