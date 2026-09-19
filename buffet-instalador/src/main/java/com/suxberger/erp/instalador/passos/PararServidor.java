package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.Passo;

/** Atualização: para o serviço do servidor antes de trocar os arquivos (os terminais reconectam sozinhos depois). */
public class PararServidor implements Passo {

    @Override
    public String nome() {
        return "Parar o servidor";
    }

    @Override
    public void executar(Contexto contexto) {
        contexto.tentar(contexto.pastas().servico().toString(), "stop");
    }
}
