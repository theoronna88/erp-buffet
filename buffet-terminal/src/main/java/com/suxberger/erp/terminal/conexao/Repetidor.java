package com.suxberger.erp.terminal.conexao;

import com.suxberger.erp.terminal.api.ServidorIndisponivelException;
import java.util.function.Supplier;

/**
 * Repete uma chamada ao servidor depois que a conexão volta (seção 5.4 do plano). Use só com escritas que levam a
 * mesma chave de idempotência em todas as tentativas (a chave é criada fora da chamada) ou com leituras: assim a
 * repetição nunca gera lançamento duplicado. Erros de negócio não são repetidos.
 */
public class Repetidor implements ExecucaoResiliente {

    private final MonitorConexao monitor;

    public Repetidor(MonitorConexao monitor) {
        this.monitor = monitor;
    }

    /** Bloqueante: rode fora da thread do JavaFX. */
    @Override
    public <T> T executar(Supplier<T> chamada) throws InterruptedException {
        while (true) {
            try {
                return chamada.get();
            } catch (ServidorIndisponivelException e) {
                monitor.perdeuConexao(e);
                monitor.aguardarConexao();
            }
        }
    }
}
