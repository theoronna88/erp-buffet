package com.suxberger.erp.servidor.plataforma.seguranca;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.plataforma.web.EscritorDeProblemas;
import com.suxberger.erp.servidor.plataforma.web.Problemas;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * Respostas 401 e 403 geradas pelos filtros de segurança, antes de chegar a um controller. Usam o mesmo formato
 * Problem Details com {@code codigo} do resto da API.
 */
@Component
class RespostasDeSeguranca implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final EscritorDeProblemas escritor;

    RespostasDeSeguranca(EscritorDeProblemas escritor) {
        this.escritor = escritor;
    }

    @Override
    public void commence(HttpServletRequest requisicao, HttpServletResponse resposta, AuthenticationException erro)
            throws IOException {
        escritor.escrever(requisicao, resposta, Problemas.de(CodigoErro.NAO_AUTENTICADO, "Autenticação necessária."));
    }

    @Override
    public void handle(HttpServletRequest requisicao, HttpServletResponse resposta, AccessDeniedException erro)
            throws IOException {
        escritor.escrever(
                requisicao, resposta, Problemas.de(CodigoErro.SEM_PERMISSAO, "Operador sem permissão para esta ação."));
    }
}
