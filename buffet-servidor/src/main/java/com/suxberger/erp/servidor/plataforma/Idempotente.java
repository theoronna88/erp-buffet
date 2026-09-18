package com.suxberger.erp.servidor.plataforma;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um endpoint de escrita que exige o cabeçalho {@code Idempotency-Key} (seção 9.6 do plano). Sem ele, a
 * requisição é recusada com {@code CHAVE_IDEMPOTENCIA_AUSENTE}. Com ele, repetir a requisição devolve a resposta
 * original sem executar o comando de novo.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotente {}
