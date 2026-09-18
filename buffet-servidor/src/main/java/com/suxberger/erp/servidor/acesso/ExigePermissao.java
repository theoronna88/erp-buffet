package com.suxberger.erp.servidor.acesso;

import com.suxberger.erp.contrato.acesso.Permissao;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Exige que o operador logado tenha ao menos uma das permissões. O servidor confere em toda requisição, mesmo que
 * a tela esteja oculta no terminal (instrução 10 do plano).
 *
 * <p>Com {@code permiteAutorizacao = true}, um operador sem a permissão pode agir se a requisição trouxer, no
 * cabeçalho {@code X-Autorizador-Pin}, o PIN de outro operador que a tenha; o autorizador fica disponível em
 * {@link AcessoApi#autorizador()} para a auditoria.
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ExigePermissao {

    Permissao[] value();

    boolean permiteAutorizacao() default false;
}
