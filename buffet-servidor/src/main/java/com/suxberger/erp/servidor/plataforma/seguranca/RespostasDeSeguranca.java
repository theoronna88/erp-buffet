package com.suxberger.erp.servidor.plataforma.seguranca;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.plataforma.web.Problemas;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Respostas 401 e 403 geradas pelos filtros de segurança, antes de chegar a um controller. Usam o mesmo formato
 * Problem Details com {@code codigo} do resto da API.
 */
@Component
class RespostasDeSeguranca implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper json;

    RespostasDeSeguranca(JsonMapper json) {
        this.json = json;
    }

    @Override
    public void commence(HttpServletRequest requisicao, HttpServletResponse resposta, AuthenticationException erro)
            throws IOException {
        escrever(resposta, Problemas.de(CodigoErro.NAO_AUTENTICADO, "Autenticação necessária."), requisicao);
    }

    @Override
    public void handle(HttpServletRequest requisicao, HttpServletResponse resposta, AccessDeniedException erro)
            throws IOException {
        escrever(
                resposta, Problemas.de(CodigoErro.SEM_PERMISSAO, "Operador sem permissão para esta ação."), requisicao);
    }

    private void escrever(HttpServletResponse resposta, ProblemDetail problema, HttpServletRequest requisicao)
            throws IOException {
        problema.setInstance(java.net.URI.create(requisicao.getRequestURI()));
        resposta.setStatus(problema.getStatus());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(resposta.getOutputStream(), problema);
    }
}
