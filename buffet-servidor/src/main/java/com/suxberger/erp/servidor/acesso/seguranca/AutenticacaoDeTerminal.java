package com.suxberger.erp.servidor.acesso.seguranca;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** {@code Authentication} do Spring Security para um terminal autenticado; as autoridades são as permissões. */
class AutenticacaoDeTerminal extends AbstractAuthenticationToken {

    private final Identidade identidade;

    AutenticacaoDeTerminal(Identidade identidade) {
        super(identidade.permissoes().stream()
                .map(p -> new SimpleGrantedAuthority(p.name()))
                .toList());
        this.identidade = identidade;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return "";
    }

    @Override
    public Identidade getPrincipal() {
        return identidade;
    }
}
