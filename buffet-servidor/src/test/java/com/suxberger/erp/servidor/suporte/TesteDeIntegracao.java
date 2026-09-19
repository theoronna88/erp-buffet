package com.suxberger.erp.servidor.suporte;

import com.suxberger.erp.servidor.TestcontainersConfiguration;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Teste de integração com o servidor inteiro em porta aleatória e PostgreSQL real. Todos os testes com esta anotação
 * compartilham o mesmo contexto do Spring (subida única).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "buffet.acesso.custo-bcrypt=4",
            "buffet.licenca.exigir=false",
            "buffet.instalacao.senha=" + TesteDeIntegracao.SENHA_INSTALACAO
        })
@Import({TestcontainersConfiguration.class, SegurancaDeTesteConfig.class, ApiDeTesteConfig.class})
public @interface TesteDeIntegracao {

    String SENHA_INSTALACAO = "senha-de-teste";
}
