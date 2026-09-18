package com.suxberger.erp.servidor.acesso.operador;

import com.suxberger.erp.contrato.acesso.SalvarOperador;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Instalação nova: sem nenhum operador, cria o "Administrador" (papéis Gerente e Suporte) com o PIN da variável
 * {@code BUFFET_PIN_INICIAL}. O PIN nunca é registrado em log.
 */
@Component
@Order(90)
class OperadorInicial implements ApplicationRunner {

    static final UUID GERENTE = UUID.fromString("01920000-0000-7000-8000-000000000003");
    static final UUID SUPORTE = UUID.fromString("01920000-0000-7000-8000-000000000004");

    private static final Logger log = LoggerFactory.getLogger(OperadorInicial.class);

    private final OperadorService operadores;
    private final String pinInicial;

    OperadorInicial(OperadorService operadores, @Value("${buffet.acesso.pin-inicial:}") String pinInicial) {
        this.operadores = operadores;
        this.pinInicial = pinInicial;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        if (operadores.existeAlgum()) {
            return;
        }
        if (pinInicial.isBlank()) {
            log.warn("Nenhum operador cadastrado. Defina BUFFET_PIN_INICIAL (4 a 6 dígitos) e reinicie o servidor"
                    + " para criar o Administrador.");
            return;
        }
        operadores.criar(new SalvarOperador("Administrador", pinInicial, true, Set.of(GERENTE, SUPORTE)));
        log.warn("Operador Administrador criado com o PIN de BUFFET_PIN_INICIAL. Troque o PIN depois do primeiro"
                + " acesso.");
    }
}
