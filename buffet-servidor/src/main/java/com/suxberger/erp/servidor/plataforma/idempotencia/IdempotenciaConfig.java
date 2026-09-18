package com.suxberger.erp.servidor.plataforma.idempotencia;

import com.suxberger.erp.servidor.plataforma.web.EscritorDeProblemas;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class IdempotenciaConfig implements WebMvcConfigurer {

    /** Depois da segurança (ordem -100): só requisições autenticadas chegam a reservar chave. */
    static final int ORDEM_FILTRO = 0;

    @Bean
    FilterRegistrationBean<FiltroIdempotencia> filtroIdempotencia(
            RepositorioIdempotencia repositorio, PlatformTransactionManager transacoes, EscritorDeProblemas problemas) {
        FilterRegistrationBean<FiltroIdempotencia> registro =
                new FilterRegistrationBean<>(new FiltroIdempotencia(repositorio, transacoes, problemas));
        registro.setOrder(ORDEM_FILTRO);
        return registro;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(new ExigenciaDeChave());
    }
}
