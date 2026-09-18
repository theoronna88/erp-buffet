package com.suxberger.erp.servidor.acesso;

import com.suxberger.erp.servidor.acesso.operador.Operador;
import com.suxberger.erp.servidor.acesso.operador.OperadorRepository;
import com.suxberger.erp.servidor.acesso.terminal.Terminal;
import com.suxberger.erp.servidor.acesso.terminal.TerminalRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
class NomesDeAcessoJpa implements NomesDeAcesso {

    private static final String DESCONHECIDO = "—";

    private final OperadorRepository operadores;
    private final TerminalRepository terminais;

    NomesDeAcessoJpa(OperadorRepository operadores, TerminalRepository terminais) {
        this.operadores = operadores;
        this.terminais = terminais;
    }

    @Override
    public String operador(UUID id) {
        return id == null
                ? DESCONHECIDO
                : operadores.findById(id).map(Operador::getNome).orElse(DESCONHECIDO);
    }

    @Override
    public String terminal(UUID id) {
        return id == null
                ? DESCONHECIDO
                : terminais.findById(id).map(Terminal::getNome).orElse(DESCONHECIDO);
    }
}
