package com.suxberger.erp.terminal.pareamento;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.ParearTerminal;
import com.suxberger.erp.contrato.acesso.TerminalCadastrado;
import java.net.URI;
import java.util.List;

/** Pareamento pelo técnico, com a senha de instalação. Bloqueante. */
public interface ServicoDePareamento {

    /** Terminais já cadastrados, para "substituir máquina". */
    List<TerminalCadastrado> terminais(URI servidor, String senhaInstalacao);

    CredenciaisTerminal parear(URI servidor, ParearTerminal pedido);
}
