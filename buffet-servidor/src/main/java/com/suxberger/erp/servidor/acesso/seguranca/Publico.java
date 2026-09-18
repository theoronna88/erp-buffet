package com.suxberger.erp.servidor.acesso.seguranca;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Endpoint sem terminal autenticado (pareamento pelo técnico, com a senha de instalação). Também precisa estar liberado na segurança HTTP. */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Publico {}
