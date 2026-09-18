package com.suxberger.erp.terminal.pareamento;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import java.net.URI;

public interface ServicoDePareamento {

    /** Troca o código gerado na gerência pelas credenciais do terminal. Bloqueante. */
    CredenciaisTerminal usar(URI servidor, String codigo, String versaoApp);
}
