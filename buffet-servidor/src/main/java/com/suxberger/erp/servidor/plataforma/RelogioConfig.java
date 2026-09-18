package com.suxberger.erp.servidor.plataforma;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Relógio do servidor, em UTC (seção 9.1 do plano). Injetado para que prazos e validades sejam testáveis. */
@Configuration(proxyBeanMethods = false)
class RelogioConfig {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
