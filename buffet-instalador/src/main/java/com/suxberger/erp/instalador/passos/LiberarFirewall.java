package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.Passo;

/** Libera a porta do servidor no Firewall do Windows para os terminais da rede (o banco continua fechado). */
public class LiberarFirewall implements Passo {

    static final String REGRA = "ERP Buffet - Servidor";

    @Override
    public String nome() {
        return "Liberar a porta no firewall";
    }

    @Override
    public void executar(Contexto contexto) {
        contexto.tentar("netsh", "advfirewall", "firewall", "delete", "rule", "name=" + REGRA);
        contexto.exigir(
                "Não foi possível liberar a porta no firewall",
                "netsh",
                "advfirewall",
                "firewall",
                "add",
                "rule",
                "name=" + REGRA,
                "dir=in",
                "action=allow",
                "protocol=TCP",
                "localport=" + contexto.respostas().porta(),
                "profile=any");
    }
}
