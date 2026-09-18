package com.suxberger.erp.servidor.plataforma.idempotencia;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.plataforma.Idempotente;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** Recusa chamadas a endpoints {@link Idempotente} sem o cabeçalho {@code Idempotency-Key}. */
class ExigenciaDeChave implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest requisicao, HttpServletResponse resposta, Object handler) {
        if (handler instanceof HandlerMethod metodo
                && metodo.hasMethodAnnotation(Idempotente.class)
                && requisicao.getHeader(Cabecalhos.IDEMPOTENCY_KEY) == null) {
            throw new ErroNegocioException(
                    CodigoErro.CHAVE_IDEMPOTENCIA_AUSENTE, "Esta operação exige o cabeçalho Idempotency-Key.");
        }
        return true;
    }
}
