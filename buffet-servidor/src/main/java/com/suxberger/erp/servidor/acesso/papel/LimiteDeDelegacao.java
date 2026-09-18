package com.suxberger.erp.servidor.acesso.papel;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Ninguém concede o que não tem: o operador logado só cria, altera ou atribui papéis cujas permissões ele mesmo
 * possui. Sem isso, um gerente atribuiria a si o papel Suporte e passaria a parear terminais e mexer no hardware,
 * que são do técnico.
 */
@Component
public class LimiteDeDelegacao {

    private final AcessoApi acesso;
    private final PapelService papeis;

    LimiteDeDelegacao(AcessoApi acesso, PapelService papeis) {
        this.acesso = acesso;
        this.papeis = papeis;
    }

    public void exigirPodeConceder(Set<Permissao> permissoes) {
        Set<Permissao> alem = EnumSet.noneOf(Permissao.class);
        alem.addAll(permissoes);
        alem.removeAll(acesso.permissoesAtuais());
        if (!alem.isEmpty()) {
            throw new ErroNegocioException(
                    CodigoErro.SEM_PERMISSAO,
                    "Você não pode conceder permissões que não tem: "
                            + alem.stream().map(Enum::name).sorted().toList() + ".");
        }
    }

    /** Os papéis juntos não podem somar permissões que o operador logado não tem. */
    public void exigirPodeAtribuir(Collection<UUID> papelIds) {
        exigirPodeConceder(papeis.permissoesDe(papelIds));
    }
}
