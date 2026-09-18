package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.acesso.CodigoPareamento;
import com.suxberger.erp.contrato.acesso.GerarCodigoPareamento;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Instalação nova: sem nenhum terminal ativo, não há onde gerar um código de pareamento. O servidor gera um, válido
 * por 24 horas, e o mostra no log para o primeiro terminal.
 */
@Component
@Order(100)
class PareamentoInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PareamentoInicial.class);

    private final PareamentoService pareamento;

    PareamentoInicial(PareamentoService pareamento) {
        this.pareamento = pareamento;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        if (pareamento.existeTerminalAtivo()) {
            return;
        }
        CodigoPareamento codigo =
                pareamento.gerar(new GerarCodigoPareamento("Terminal 1", null), Optional.empty(), Duration.ofHours(24));
        log.warn(
                "Nenhum terminal pareado. Código de pareamento para o primeiro terminal: {} (válido até {})",
                codigo.codigo(),
                codigo.expiraEm());
    }
}
