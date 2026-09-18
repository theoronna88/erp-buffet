package com.suxberger.erp.servidor.plataforma.idempotencia;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Apaga diariamente as chaves com mais de 48 horas (seção 9.6 do plano). */
@Component
class LimpezaIdempotencia {

    static final Duration RETENCAO = Duration.ofHours(48);

    private static final Logger log = LoggerFactory.getLogger(LimpezaIdempotencia.class);

    private final RepositorioIdempotencia repositorio;

    LimpezaIdempotencia(RepositorioIdempotencia repositorio) {
        this.repositorio = repositorio;
    }

    @Scheduled(cron = "${buffet.idempotencia.limpeza-cron:0 30 4 * * *}", zone = "America/Sao_Paulo")
    void limpar() {
        int apagadas = repositorio.apagarMaisAntigasQue(RETENCAO);
        log.info("Limpeza de idempotência: {} chaves apagadas", apagadas);
    }
}
