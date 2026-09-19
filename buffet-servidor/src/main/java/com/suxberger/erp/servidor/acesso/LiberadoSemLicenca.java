package com.suxberger.erp.servidor.acesso;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Endpoint que continua funcionando com a licença vencida: login, configuração do próprio terminal e instalação da
 * licença nova (para o restaurante voltar a operar assim que ela entra). Todo o resto é bloqueado.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface LiberadoSemLicenca {}
