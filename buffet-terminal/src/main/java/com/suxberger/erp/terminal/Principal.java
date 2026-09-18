package com.suxberger.erp.terminal;

import com.suxberger.erp.terminal.config.ArquivoDeConfiguracao;
import java.nio.file.Path;
import javafx.application.Application;

/**
 * Ponto de entrada. Fica fora de {@link App} para o JavaFX subir a partir do classpath (sem module-path) e para
 * definir a pasta de logs antes de o Logback iniciar.
 */
public final class Principal {

    private Principal() {}

    public static void main(String[] argumentos) {
        Path configuracao = ArquivoDeConfiguracao.caminho(argumentos);
        String nomeDoLog = configuracao.getFileName().toString().replaceFirst("\\.properties$", "");
        System.setProperty(
                "buffet.logs.pasta",
                ArquivoDeConfiguracao.pastaDeDados().resolve("logs").toString());
        System.setProperty("buffet.logs.nome", nomeDoLog);
        Application.launch(App.class, argumentos);
    }
}
