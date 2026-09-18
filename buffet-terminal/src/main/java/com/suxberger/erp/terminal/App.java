package com.suxberger.erp.terminal;

import atlantafx.base.theme.PrimerLight;
import com.suxberger.erp.terminal.config.ArquivoDeConfiguracao;
import com.suxberger.erp.terminal.navegacao.JanelaPrincipal;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.input.InputEvent;
import javafx.stage.Stage;
import javafx.util.Duration;

/** Aplicativo do terminal: o mesmo em todas as máquinas (decisão D15). */
public class App extends Application {

    private Composicao composicao;

    @Override
    public void start(Stage palco) {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        JanelaPrincipal janela = new JanelaPrincipal();
        Scene cena = new Scene(janela.raiz(), 1024, 700);
        cena.getStylesheets().add(App.class.getResource("estilo.css").toExternalForm());
        palco.setTitle("ERP Buffet");
        palco.setScene(cena);
        palco.show();

        composicao = new Composicao(
                janela, ArquivoDeConfiguracao.caminho(getParameters().getRaw().toArray(String[]::new)));

        // Bloqueio por inatividade: qualquer toque, clique ou tecla conta como atividade.
        cena.addEventFilter(InputEvent.ANY, evento -> composicao.vigia().registrarAtividade());
        Timeline verificacao = new Timeline(
                new KeyFrame(Duration.seconds(1), evento -> composicao.vigia().verificar()));
        verificacao.setCycleCount(Timeline.INDEFINITE);
        verificacao.play();

        composicao.iniciar();
    }

    @Override
    public void stop() {
        if (composicao != null) {
            composicao.encerrar();
        }
    }
}
