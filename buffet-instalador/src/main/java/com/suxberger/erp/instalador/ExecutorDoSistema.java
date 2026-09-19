package com.suxberger.erp.instalador;

import java.io.IOException;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Executa de verdade, com tempo limite. A saída do console do Windows vem na página de código do sistema. */
public class ExecutorDoSistema implements Executor {

    private static final long LIMITE_MINUTOS = 10;

    @Override
    public Resultado executar(List<String> comando, Map<String, String> ambiente) {
        ProcessBuilder construtor = new ProcessBuilder(comando).redirectErrorStream(true);
        construtor.environment().putAll(ambiente);
        try {
            Process processo = construtor.start();
            processo.getOutputStream().close();
            byte[] saida = processo.getInputStream().readAllBytes();
            if (!processo.waitFor(LIMITE_MINUTOS, TimeUnit.MINUTES)) {
                processo.destroyForcibly();
                return new Resultado(-1, "Tempo esgotado: " + String.join(" ", comando));
            }
            return new Resultado(
                    processo.exitValue(),
                    new String(saida, Charset.forName(System.getProperty("native.encoding", "UTF-8"))).strip());
        } catch (IOException e) {
            return new Resultado(-1, "Não foi possível executar " + comando.getFirst() + ": " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Resultado(-1, "Interrompido: " + comando.getFirst());
        }
    }
}
