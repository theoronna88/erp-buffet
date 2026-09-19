package com.suxberger.erp.instalador;

import java.util.List;
import java.util.Map;

/** Executa um comando do sistema (initdb, sc, netsh, schtasks…) e devolve o código de saída e o que ele escreveu. */
public interface Executor {

    record Resultado(int codigo, String saida) {

        public boolean ok() {
            return codigo == 0;
        }
    }

    Resultado executar(List<String> comando, Map<String, String> ambiente);

    default Resultado executar(List<String> comando) {
        return executar(comando, Map.of());
    }

    default Resultado executar(String... comando) {
        return executar(List.of(comando), Map.of());
    }
}
