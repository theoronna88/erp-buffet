package com.suxberger.erp.servidor.plataforma.seguranca;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Segurança HTTP do servidor. Por enquanto só o health do Actuator é público e todo o resto é negado; a
 * autenticação por terminal (X-Terminal-Id + chave) e por PIN do operador entra nas etapas 1.4 e 1.5.
 */
@Configuration(proxyBeanMethods = false)
class SegurancaConfig {

    @Bean
    SecurityFilterChain segurancaHttp(HttpSecurity http, RespostasDeSeguranca respostas) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requisicoes -> requisicoes
                        .requestMatchers("/actuator/health", "/actuator/health/**")
                        .permitAll()
                        // Provisório: o handshake passa a exigir o terminal autenticado na etapa 1.4.
                        .requestMatchers("/ws")
                        .permitAll()
                        .anyRequest()
                        .denyAll())
                .exceptionHandling(
                        erros -> erros.authenticationEntryPoint(respostas).accessDeniedHandler(respostas))
                .build();
    }
}
