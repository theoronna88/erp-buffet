package com.suxberger.erp.instalador;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Não executa nada: registra os comandos e responde sucesso (ou o que {@code respostas} disser). Usado no modo
 * simulação e nos testes.
 */
public class ExecutorSimulado implements Executor {

    private final List<List<String>> executados = new ArrayList<>();
    private final Function<List<String>, Resultado> respostas;

    public ExecutorSimulado() {
        this(comando -> new Resultado(0, ""));
    }

    public ExecutorSimulado(Function<List<String>, Resultado> respostas) {
        this.respostas = respostas;
    }

    @Override
    public synchronized Resultado executar(List<String> comando, Map<String, String> ambiente) {
        executados.add(List.copyOf(comando));
        return respostas.apply(comando);
    }

    public synchronized List<List<String>> executados() {
        return List.copyOf(executados);
    }

    /** Os comandos como linhas de texto, para conferir nos testes. */
    public synchronized List<String> linhas() {
        return executados.stream().map(c -> String.join(" ", c)).toList();
    }
}
