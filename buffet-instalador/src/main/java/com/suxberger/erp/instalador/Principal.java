package com.suxberger.erp.instalador;

import java.util.List;
import javafx.application.Application;

/**
 * Ponto de entrada. No Windows, sem permissão de administrador, abre de novo pedindo elevação (o técnico só confirma
 * o aviso do Windows).
 */
public final class Principal {

    private Principal() {}

    public static void main(String[] argumentos) {
        Configuracao configuracao = Configuracao.dos(List.of(argumentos));
        if (!configuracao.simulacao() && !administrador()) {
            String executavel = System.getProperty("jpackage.app-path");
            if (executavel != null) {
                new ExecutorDoSistema()
                        .executar(
                                "powershell",
                                "-NoProfile",
                                "-Command",
                                "Start-Process -FilePath '" + executavel.replace("'", "''") + "' -Verb RunAs");
                return;
            }
        }
        Application.launch(AplicacaoInstalador.class, argumentos);
    }

    private static boolean administrador() {
        return new ExecutorDoSistema().executar("net", "session").ok();
    }
}
