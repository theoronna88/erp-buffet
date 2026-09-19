package com.suxberger.erp.instalador;

import java.nio.file.Path;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Tudo que os passos da instalação compartilham: respostas, pastas, pacote, executor e o que foi decidido no caminho. */
public class Contexto {

    /** Espera algo ficar pronto (serviço subir), verificando de tempos em tempos. */
    public interface Espera {
        boolean ate(Duration limite, BooleanSupplier pronto);
    }

    private final Respostas respostas;
    private final Pastas pastas;
    private final Path pacote;
    private final Executor executor;
    private final Espera espera;
    private final Consumer<String> registro;
    private final boolean simulacao;

    private int portaDoBanco = 5432;
    private String senhaDoPostgres;
    private String senhaDoBuffet;
    private String nomeDaMaquina = "";

    public Contexto(
            Respostas respostas,
            Pastas pastas,
            Path pacote,
            Executor executor,
            Espera espera,
            Consumer<String> registro,
            boolean simulacao) {
        this.respostas = respostas;
        this.pastas = pastas;
        this.pacote = pacote;
        this.executor = executor;
        this.espera = espera;
        this.registro = registro;
        this.simulacao = simulacao;
    }

    /** Espera real: verifica a cada segundo. */
    public static Espera esperaReal() {
        return (limite, pronto) -> {
            long fim = System.nanoTime() + limite.toNanos();
            while (System.nanoTime() < fim) {
                if (pronto.getAsBoolean()) {
                    return true;
                }
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
            return pronto.getAsBoolean();
        };
    }

    /**
     * Executa e exige sucesso.
     *
     * @throws FalhaNaInstalacao com a saída do comando
     */
    public Executor.Resultado exigir(
            String motivo, java.util.List<String> comando, java.util.Map<String, String> ambiente) {
        Executor.Resultado resultado = executor.executar(comando, ambiente);
        registrar("> " + String.join(" ", comando) + (resultado.ok() ? "" : "  [código " + resultado.codigo() + "]"));
        if (!resultado.saida().isBlank()) {
            registrar(resultado.saida());
        }
        if (!resultado.ok()) {
            throw new FalhaNaInstalacao(
                    motivo + (resultado.saida().isBlank() ? "" : ": " + ultimaLinha(resultado.saida())));
        }
        return resultado;
    }

    public Executor.Resultado exigir(String motivo, String... comando) {
        return exigir(motivo, java.util.List.of(comando), java.util.Map.of());
    }

    /** Executa sem exigir sucesso (limpezas, consultas). */
    public Executor.Resultado tentar(String... comando) {
        Executor.Resultado resultado = executor.executar(java.util.List.of(comando), java.util.Map.of());
        registrar("> " + String.join(" ", comando) + "  [código " + resultado.codigo() + "]");
        return resultado;
    }

    public void registrar(String linha) {
        registro.accept(linha);
    }

    private static String ultimaLinha(String saida) {
        String[] linhas = saida.strip().split("\\R");
        return linhas[linhas.length - 1];
    }

    public Respostas respostas() {
        return respostas;
    }

    public Pastas pastas() {
        return pastas;
    }

    public Path pacote() {
        return pacote;
    }

    public Executor executor() {
        return executor;
    }

    public Espera espera() {
        return espera;
    }

    public boolean simulacao() {
        return simulacao;
    }

    public int portaDoBanco() {
        return portaDoBanco;
    }

    public void portaDoBanco(int porta) {
        this.portaDoBanco = porta;
    }

    public String senhaDoPostgres() {
        return senhaDoPostgres;
    }

    public void senhaDoPostgres(String senha) {
        this.senhaDoPostgres = senha;
    }

    public String senhaDoBuffet() {
        return senhaDoBuffet;
    }

    public void senhaDoBuffet(String senha) {
        this.senhaDoBuffet = senha;
    }

    public String nomeDaMaquina() {
        return nomeDaMaquina;
    }

    public void nomeDaMaquina(String nome) {
        this.nomeDaMaquina = nome;
    }
}
