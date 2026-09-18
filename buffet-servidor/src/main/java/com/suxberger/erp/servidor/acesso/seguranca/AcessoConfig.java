package com.suxberger.erp.servidor.acesso.seguranca;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
class AcessoConfig {

    /**
     * BCrypt para os PINs. Custo padrão 8 (cerca de 5 ms por comparação): o login compara o PIN com cada operador
     * ativo, algumas dezenas por restaurante. Os testes usam o custo mínimo.
     */
    @Bean
    PasswordEncoder codificadorDePin(@Value("${buffet.acesso.custo-bcrypt:8}") int custo) {
        return new BCryptPasswordEncoder(custo);
    }
}
