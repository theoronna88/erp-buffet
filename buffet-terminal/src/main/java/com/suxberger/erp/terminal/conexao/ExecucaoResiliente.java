package com.suxberger.erp.terminal.conexao;

import java.util.function.Supplier;

/** Executa uma chamada ao servidor repetindo-a quando a conexão volta ({@link Repetidor}). */
@FunctionalInterface
public interface ExecucaoResiliente {

    ExecucaoResiliente DIRETA = Supplier::get;

    <T> T executar(Supplier<T> chamada) throws InterruptedException;
}
