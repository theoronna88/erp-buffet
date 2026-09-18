package com.suxberger.erp.servidor.suporte;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Libera {@code /teste/**} para controllers de teste de infraestrutura, sem afetar a segurança da API real. */
@TestConfiguration(proxyBeanMethods = false)
public class SegurancaDeTesteConfig {

    @Bean
    @Order(0)
    SecurityFilterChain segurancaDeTeste(HttpSecurity http) throws Exception {
        return http.securityMatcher("/teste/**")
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(r -> r.anyRequest().permitAll())
                .build();
    }
}
