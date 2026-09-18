package com.suxberger.erp.servidor.acesso;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * O endpoint só exige o terminal autenticado, sem operador logado (login, configuração do próprio terminal). Sem
 * esta anotação, todo endpoint da API exige uma sessão de operador.
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface SemOperador {}
