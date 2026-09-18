package com.suxberger.erp.servidor.acesso.seguranca;

import com.suxberger.erp.servidor.acesso.sessao.SessaoService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class PermissoesConfig implements WebMvcConfigurer {

    private final SessaoService sessoes;

    PermissoesConfig(SessaoService sessoes) {
        this.sessoes = sessoes;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        // Antes de qualquer outro interceptor: sem permissão, nada da requisição é processado.
        registro.addInterceptor(new ControleDePermissoes(sessoes)).order(-100);
    }
}
