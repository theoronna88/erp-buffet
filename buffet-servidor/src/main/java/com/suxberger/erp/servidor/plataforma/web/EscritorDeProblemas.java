package com.suxberger.erp.servidor.plataforma.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Escreve Problem Details diretamente na resposta, para erros gerados em filtros (fora do Spring MVC). */
@Component
public class EscritorDeProblemas {

    private final JsonMapper json;

    EscritorDeProblemas(JsonMapper json) {
        this.json = json;
    }

    public void escrever(HttpServletRequest requisicao, HttpServletResponse resposta, ProblemDetail problema)
            throws IOException {
        problema.setInstance(URI.create(requisicao.getRequestURI()));
        resposta.setStatus(problema.getStatus());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(resposta.getOutputStream(), problema);
    }
}
