package com.suxberger.erp.terminal;

import java.io.IOException;
import java.util.List;
import javafx.application.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reabre o aplicativo (depois de trocar o endereço do servidor). Instalado pelo {@code jpackage}, abre de novo o
 * próprio executável; em desenvolvimento, só fecha.
 */
final class Reinicio {

    private static final Logger log = LoggerFactory.getLogger(Reinicio.class);

    private Reinicio() {}

    static void reiniciar(List<String> argumentos) {
        String executavel = System.getProperty("jpackage.app-path");
        if (executavel != null) {
            try {
                new ProcessBuilder(concatenar(executavel, argumentos)).start();
            } catch (IOException e) {
                log.warn("Não foi possível reabrir o aplicativo: {}", e.getMessage());
            }
        } else {
            log.info("Em desenvolvimento: abra o terminal de novo para usar o endereço novo.");
        }
        Platform.exit();
        System.exit(0);
    }

    private static List<String> concatenar(String executavel, List<String> argumentos) {
        java.util.ArrayList<String> comando = new java.util.ArrayList<>();
        comando.add(executavel);
        comando.addAll(argumentos);
        return comando;
    }
}
