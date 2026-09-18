package com.suxberger.erp.servidor.acesso.seguranca;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.plataforma.Autoria;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.plataforma.FonteDeAutoria;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/** {@link AcessoApi} e {@link FonteDeAutoria} a partir do contexto de segurança da requisição. */
@Component
class AcessoDaRequisicao implements AcessoApi, FonteDeAutoria {

    static final String ATRIBUTO_AUTORIZADOR = AcessoDaRequisicao.class.getName() + ".autorizador";

    @Override
    public UUID terminalAtual() {
        return identidade()
                .map(Identidade::terminalId)
                .orElseThrow(() -> new ErroNegocioException(CodigoErro.NAO_AUTENTICADO, "Terminal não autenticado."));
    }

    @Override
    public Optional<UUID> operadorAtual() {
        return identidade().flatMap(Identidade::operadorId);
    }

    @Override
    public Set<Permissao> permissoesAtuais() {
        return identidade().map(Identidade::permissoes).orElse(Set.of());
    }

    @Override
    public Optional<UUID> autorizador() {
        return Optional.ofNullable(RequestContextHolder.getRequestAttributes())
                .map(a -> (UUID) a.getAttribute(ATRIBUTO_AUTORIZADOR, RequestAttributes.SCOPE_REQUEST));
    }

    @Override
    public Autoria atual() {
        return identidade()
                .map(i -> new Autoria(Optional.of(i.terminalId()), i.operadorId()))
                .orElse(Autoria.ANONIMA);
    }

    static Optional<Identidade> identidade() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao != null && autenticacao.getPrincipal() instanceof Identidade identidade
                ? Optional.of(identidade)
                : Optional.empty();
    }
}
