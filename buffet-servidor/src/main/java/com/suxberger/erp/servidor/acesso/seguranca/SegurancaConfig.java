package com.suxberger.erp.servidor.acesso.seguranca;

import com.suxberger.erp.servidor.acesso.sessao.SessaoService;
import com.suxberger.erp.servidor.acesso.terminal.TerminalService;
import com.suxberger.erp.servidor.plataforma.web.EscritorDeProblemas;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

/**
 * Segurança HTTP (seção 9.5 do plano). Público: o health do Actuator e o pareamento pelo técnico (protegido pela senha de instalação). Todo o resto,
 * inclusive o WebSocket, exige o terminal autenticado; operador e permissões são conferidos por endpoint.
 */
@Configuration(proxyBeanMethods = false)
class SegurancaConfig {

    @Bean
    SecurityFilterChain segurancaHttp(
            HttpSecurity http,
            RespostasDeSeguranca respostas,
            TerminalService terminais,
            SessaoService sessoes,
            EscritorDeProblemas problemas)
            throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(
                        new FiltroDeAutenticacao(terminais, sessoes, problemas), AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(requisicoes -> requisicoes
                        .requestMatchers("/actuator/health", "/actuator/health/**")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/instalacao/**")
                        .permitAll()
                        // Versão e instalador do terminal: o terminal desatualizado se atualiza antes de tudo.
                        .requestMatchers(HttpMethod.GET, "/api/v1/versao", "/api/v1/versao/**")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .exceptionHandling(
                        erros -> erros.authenticationEntryPoint(respostas).accessDeniedHandler(respostas))
                .build();
    }
}
