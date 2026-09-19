package com.suxberger.erp.servidor.acesso.seguranca;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.licenca.SituacaoLicenca;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.acesso.LiberadoSemLicenca;
import com.suxberger.erp.servidor.acesso.LicencaApi;
import com.suxberger.erp.servidor.acesso.SemOperador;
import com.suxberger.erp.servidor.acesso.sessao.SessaoService;
import com.suxberger.erp.servidor.acesso.versao.Versoes;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Confere operador e permissões em todo endpoint da API, a partir das anotações (instrução 10 do plano: esconder um
 * botão não é segurança). Sem {@link SemOperador}, exige sessão de operador; com {@link ExigePermissao}, exige ao
 * menos uma das permissões, ou o PIN de um autorizador que a tenha, quando a ação permite.
 */
class ControleDePermissoes implements HandlerInterceptor {

    private final SessaoService sessoes;
    private final LicencaApi licenca;
    private final Versoes versoes;

    ControleDePermissoes(SessaoService sessoes, LicencaApi licenca, Versoes versoes) {
        this.sessoes = sessoes;
        this.licenca = licenca;
        this.versoes = versoes;
    }

    @Override
    public boolean preHandle(HttpServletRequest requisicao, HttpServletResponse resposta, Object handler) {
        if (!(handler instanceof HandlerMethod metodo)
                || !requisicao.getRequestURI().startsWith("/api/")) {
            return true;
        }
        // Terminal de versão incompatível: precisa se atualizar (ele confere a versão antes e se atualiza sozinho).
        String versaoDoTerminal = requisicao.getHeader(Cabecalhos.VERSAO_APP);
        if (!metodo.hasMethodAnnotation(Publico.class) && !versoes.atual().aceita(versaoDoTerminal)) {
            throw new ErroNegocioException(
                    CodigoErro.VERSAO_INCOMPATIVEL,
                    "Este terminal (versão " + versaoDoTerminal + ") precisa ser atualizado para a versão "
                            + versoes.atual().servidor() + " do servidor.");
        }
        // Licença vencida: nada opera, nem o pareamento, até instalar a licença nova.
        if (!anotado(metodo, LiberadoSemLicenca.class)) {
            SituacaoLicenca situacao = licenca.situacao();
            if (situacao.bloqueada()) {
                throw new ErroNegocioException(CodigoErro.LICENCA_VENCIDA, situacao.mensagem());
            }
        }
        if (metodo.hasMethodAnnotation(Publico.class)) {
            return true;
        }
        Identidade identidade = AcessoDaRequisicao.identidade()
                .orElseThrow(() -> new ErroNegocioException(CodigoErro.NAO_AUTENTICADO, "Terminal não autenticado."));

        if (!anotado(metodo, SemOperador.class) && identidade.operadorId().isEmpty()) {
            throw new ErroNegocioException(
                    CodigoErro.SESSAO_NECESSARIA, "Sessão encerrada ou expirada. Entre com o PIN de novo.");
        }

        Optional<ExigePermissao> exigencia = Optional.ofNullable(
                        AnnotatedElementUtils.findMergedAnnotation(metodo.getMethod(), ExigePermissao.class))
                .or(() -> Optional.ofNullable(
                        AnnotatedElementUtils.findMergedAnnotation(metodo.getBeanType(), ExigePermissao.class)));
        exigencia.ifPresent(e -> conferir(e, identidade, requisicao));
        return true;
    }

    private void conferir(ExigePermissao exigencia, Identidade identidade, HttpServletRequest requisicao) {
        Set<Permissao> exigidas = EnumSet.copyOf(List.of(exigencia.value()));
        if (!Collections.disjoint(identidade.permissoes(), exigidas)) {
            return;
        }
        String pinAutorizador = requisicao.getHeader(Cabecalhos.AUTORIZADOR_PIN);
        if (!exigencia.permiteAutorizacao() || pinAutorizador == null || pinAutorizador.isBlank()) {
            throw new ErroNegocioException(CodigoErro.SEM_PERMISSAO, "Operador sem permissão para esta ação.");
        }
        requisicao.setAttribute(
                AcessoDaRequisicao.ATRIBUTO_AUTORIZADOR,
                sessoes.autorizar(identidade.terminalId(), pinAutorizador.strip(), exigidas));
    }

    private static boolean anotado(HandlerMethod metodo, Class<? extends java.lang.annotation.Annotation> anotacao) {
        return metodo.hasMethodAnnotation(anotacao)
                || AnnotatedElementUtils.hasAnnotation(metodo.getBeanType(), anotacao);
    }
}
