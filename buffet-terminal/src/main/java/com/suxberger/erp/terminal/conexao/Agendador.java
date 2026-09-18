package com.suxberger.erp.terminal.conexao;

import java.time.Duration;

/** Executa uma tarefa depois de um atraso, fora da thread do JavaFX. Separado para os testes controlarem o tempo. */
@FunctionalInterface
public interface Agendador {

    void agendar(Runnable tarefa, Duration atraso);
}
