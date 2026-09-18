package com.suxberger.erp.servidor.acesso.seguranca;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
class AcessoConfig {

    /**
     * BCrypt para os PINs. Custo 8 (cerca de 5 ms por comparação): o login compara o PIN com cada operador ativo.
     */
    @Bean
    PasswordEncoder codificadorDePin() {
        return new BCryptPasswordEncoder(8);
    }
}
