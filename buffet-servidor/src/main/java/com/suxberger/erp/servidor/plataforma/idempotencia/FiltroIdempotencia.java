package com.suxberger.erp.servidor.plataforma.idempotencia;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.plataforma.web.EscritorDeProblemas;
import com.suxberger.erp.servidor.plataforma.web.Problemas;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

/**
 * Idempotência das requisições de escrita (seção 9.6 do plano).
 *
 * <p>Quando a requisição traz {@code Idempotency-Key}, o filtro abre a transação que envolve o comando inteiro:
 * reserva a chave, executa o controller (cujos serviços participam da mesma transação), grava a resposta e faz o
 * commit. Só respostas 2xx são gravadas; em erro, tudo é desfeito e a repetição executa de novo. Uma repetição com
 * a mesma chave devolve a resposta gravada; com outro corpo, é recusada.
 */
class FiltroIdempotencia extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(FiltroIdempotencia.class);
    private static final Set<String> METODOS_DE_ESCRITA = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final RepositorioIdempotencia repositorio;
    private final PlatformTransactionManager transacoes;
    private final EscritorDeProblemas problemas;

    FiltroIdempotencia(
            RepositorioIdempotencia repositorio, PlatformTransactionManager transacoes, EscritorDeProblemas problemas) {
        this.repositorio = repositorio;
        this.transacoes = transacoes;
        this.problemas = problemas;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requisicao) {
        return !METODOS_DE_ESCRITA.contains(requisicao.getMethod())
                || requisicao.getHeader(Cabecalhos.IDEMPOTENCY_KEY) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        UUID chave;
        try {
            chave = UUID.fromString(requisicao.getHeader(Cabecalhos.IDEMPOTENCY_KEY));
        } catch (IllegalArgumentException e) {
            problemas.escrever(
                    requisicao,
                    resposta,
                    Problemas.de(CodigoErro.REQUISICAO_INVALIDA, "Idempotency-Key precisa ser um UUID."));
            return;
        }

        RequisicaoComCorpo comCorpo = new RequisicaoComCorpo(requisicao);
        String hash = hash(requisicao.getMethod(), requisicao.getRequestURI(), comCorpo.corpo());

        TransactionStatus transacao = transacoes.getTransaction(new DefaultTransactionDefinition());
        boolean nova;
        try {
            nova = repositorio.reservar(chave, requisicao.getMethod(), requisicao.getRequestURI(), hash);
        } catch (RuntimeException e) {
            transacoes.rollback(transacao);
            throw e;
        }

        if (!nova) {
            transacoes.rollback(transacao);
            repetir(chave, hash, requisicao, resposta);
            return;
        }

        executar(transacao, chave, comCorpo, resposta, cadeia);
    }

    private void executar(
            TransactionStatus transacao,
            UUID chave,
            RequisicaoComCorpo requisicao,
            HttpServletResponse resposta,
            FilterChain cadeia)
            throws ServletException, IOException {
        ContentCachingResponseWrapper emMemoria = new ContentCachingResponseWrapper(resposta);
        try {
            cadeia.doFilter(requisicao, emMemoria);
        } catch (IOException | ServletException | RuntimeException e) {
            transacoes.rollback(transacao);
            throw e;
        }

        int status = emMemoria.getStatus();
        if (status < 200 || status >= 300) {
            transacoes.rollback(transacao);
            emMemoria.copyBodyToResponse();
            return;
        }

        try {
            repositorio.gravarResposta(
                    chave,
                    status,
                    emMemoria.getContentType(),
                    emMemoria.getHeader(HttpHeaders.LOCATION),
                    emMemoria.getContentAsByteArray());
            transacoes.commit(transacao);
        } catch (RuntimeException e) {
            log.error("Falha ao confirmar requisição idempotente {}", chave, e);
            if (!transacao.isCompleted()) {
                transacoes.rollback(transacao);
            }
            emMemoria.resetBuffer();
            boolean conflito =
                    e instanceof OptimisticLockingFailureException || e instanceof DataIntegrityViolationException;
            problemas.escrever(
                    requisicao,
                    emMemoria,
                    conflito
                            ? Problemas.de(
                                    CodigoErro.REGISTRO_ALTERADO, "Os dados mudaram em outra operação. Tente de novo.")
                            : Problemas.de(CodigoErro.ERRO_INTERNO, "Erro interno no servidor."));
        }
        emMemoria.copyBodyToResponse();
    }

    private void repetir(UUID chave, String hash, HttpServletRequest requisicao, HttpServletResponse resposta)
            throws IOException {
        RespostaGravada gravada = repositorio.buscar(chave).orElseThrow();
        if (!gravada.hashRequisicao().equals(hash)) {
            problemas.escrever(
                    requisicao,
                    resposta,
                    Problemas.de(
                            CodigoErro.CHAVE_IDEMPOTENCIA_REUTILIZADA,
                            "Esta chave de idempotência já foi usada com outra requisição."));
            return;
        }
        if (gravada.statusHttp().isEmpty()) {
            // Não deveria acontecer: a reserva espera o commit da primeira execução.
            problemas.escrever(
                    requisicao,
                    resposta,
                    Problemas.de(CodigoErro.REGISTRO_ALTERADO, "Requisição ainda em andamento. Tente de novo."));
            return;
        }
        resposta.setStatus(gravada.statusHttp().get());
        gravada.contentType().ifPresent(resposta::setContentType);
        gravada.location().ifPresent(location -> resposta.setHeader(HttpHeaders.LOCATION, location));
        resposta.setHeader(Cabecalhos.IDEMPOTENCY_REPLAYED, "true");
        if (gravada.corpo() != null) {
            resposta.getOutputStream().write(gravada.corpo());
        }
    }

    private static String hash(String metodo, String caminho, byte[] corpo) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update((metodo + " " + caminho + "\n").getBytes(StandardCharsets.UTF_8));
            sha.update(corpo);
            return HexFormat.of().formatHex(sha.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
