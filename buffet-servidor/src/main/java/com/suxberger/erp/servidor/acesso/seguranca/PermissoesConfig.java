package com.suxberger.erp.servidor.acesso.seguranca;

import com.suxberger.erp.servidor.acesso.LicencaApi;
import com.suxberger.erp.servidor.acesso.sessao.SessaoService;
import com.suxberger.erp.servidor.acesso.versao.Versoes;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class PermissoesConfig implements WebMvcConfigurer {

    private final SessaoService sessoes;
    private final LicencaApi licenca;
    private final Versoes versoes;

    PermissoesConfig(SessaoService sessoes, LicencaApi licenca, Versoes versoes) {
        this.sessoes = sessoes;
        this.licenca = licenca;
        this.versoes = versoes;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        // Antes de qualquer outro interceptor: sem permissão, nada da requisição é processado.
        registro.addInterceptor(new ControleDePermissoes(sessoes, licenca, versoes))
                .order(-100);
    }
}
