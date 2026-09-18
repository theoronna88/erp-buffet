package com.suxberger.erp.servidor.plataforma.web;

import com.suxberger.erp.contrato.erro.CampoInvalido;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Converte toda exceção que sai de um controller em Problem Details com {@code codigo} (seção 5.3 do plano). Erros
 * inesperados viram {@code ERRO_INTERNO} sem expor detalhes internos ao terminal.
 */
@RestControllerAdvice
class TratamentoDeErros extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TratamentoDeErros.class);

    @ExceptionHandler(ErroNegocioException.class)
    ProblemDetail erroNegocio(ErroNegocioException erro) {
        return Problemas.de(erro.codigo(), erro.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail registroAlterado(OptimisticLockingFailureException erro) {
        return Problemas.de(
                CodigoErro.REGISTRO_ALTERADO,
                "O registro foi alterado por outra operação. Recarregue e tente de novo.");
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail violacaoDeRestricao(ConstraintViolationException erro) {
        return Problemas.requisicaoInvalida(erro.getConstraintViolations().stream()
                .map(v -> new CampoInvalido(v.getPropertyPath().toString(), v.getMessage()))
                .toList());
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail naoAutenticado(AuthenticationException erro) {
        return Problemas.de(CodigoErro.NAO_AUTENTICADO, "Autenticação necessária.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail semPermissao(AccessDeniedException erro) {
        return Problemas.de(CodigoErro.SEM_PERMISSAO, "Operador sem permissão para esta ação.");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail erroInesperado(Exception erro) {
        log.error("Erro inesperado ao atender requisição", erro);
        return Problemas.de(CodigoErro.ERRO_INTERNO, "Erro interno no servidor.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException erro, HttpHeaders headers, HttpStatusCode status, WebRequest requisicao) {
        List<CampoInvalido> campos = erro.getBindingResult().getFieldErrors().stream()
                .map(e -> new CampoInvalido(e.getField(), e.getDefaultMessage()))
                .toList();
        return ResponseEntity.status(status).headers(headers).body(Problemas.requisicaoInvalida(campos));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception erro, Object corpo, HttpHeaders headers, HttpStatusCode status, WebRequest requisicao) {
        ResponseEntity<Object> resposta = super.handleExceptionInternal(erro, corpo, headers, status, requisicao);
        if (resposta != null && resposta.getBody() instanceof ProblemDetail problema) {
            Problemas.completarCodigo(problema);
        }
        return resposta;
    }
}
