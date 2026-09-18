package com.suxberger.erp.servidor.plataforma.web;

import com.suxberger.erp.contrato.erro.CampoInvalido;
import com.suxberger.erp.contrato.erro.CodigoErro;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/** Monta respostas Problem Details no formato de {@code ProblemaApi}: sempre com {@code codigo}. */
public final class Problemas {

    public static final String CODIGO = "codigo";
    public static final String CAMPOS = "campos";

    private Problemas() {}

    public static ProblemDetail de(CodigoErro codigo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(codigo.statusHttp()), detalhe);
        problema.setProperty(CODIGO, codigo.name());
        return problema;
    }

    public static ProblemDetail requisicaoInvalida(List<CampoInvalido> campos) {
        ProblemDetail problema = de(CodigoErro.REQUISICAO_INVALIDA, "Há campos inválidos na requisição.");
        problema.setProperty(CAMPOS, campos);
        return problema;
    }

    /** Garante o {@code codigo} em problemas gerados pelo próprio Spring. */
    static void completarCodigo(ProblemDetail problema) {
        if (problema.getProperties() == null || !problema.getProperties().containsKey(CODIGO)) {
            problema.setProperty(
                    CODIGO, CodigoErro.paraStatus(problema.getStatus()).name());
        }
    }
}
