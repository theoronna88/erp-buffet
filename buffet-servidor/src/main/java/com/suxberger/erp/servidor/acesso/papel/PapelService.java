package com.suxberger.erp.servidor.acesso.papel;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.SalvarPapel;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PapelService {

    private final PapelRepository papeis;

    PapelService(PapelRepository papeis) {
        this.papeis = papeis;
    }

    @Transactional(readOnly = true)
    public List<com.suxberger.erp.contrato.acesso.Papel> listar() {
        return papeis.findAllByOrderByNomeAsc().stream()
                .map(PapelService::paraDto)
                .toList();
    }

    public com.suxberger.erp.contrato.acesso.Papel criar(SalvarPapel dados) {
        exigirNomeLivre(dados.nome(), null);
        return paraDto(papeis.save(new Papel(dados.nome(), dados.permissoes())));
    }

    public com.suxberger.erp.contrato.acesso.Papel alterar(UUID id, SalvarPapel dados) {
        Papel papel = buscar(id);
        exigirNomeLivre(dados.nome(), id);
        papel.alterar(dados.nome(), dados.permissoes());
        return paraDto(papel);
    }

    public void excluir(UUID id) {
        Papel papel = buscar(id);
        if (papel.isDeSistema()) {
            throw new ErroNegocioException(
                    CodigoErro.PAPEL_DE_SISTEMA, "Papéis padrão podem ser editados, mas não excluídos.");
        }
        if (papeis.estaEmUso(id)) {
            throw new ErroNegocioException(
                    CodigoErro.PAPEL_EM_USO, "O papel está atribuído a operadores. Retire-o deles antes.");
        }
        papeis.delete(papel);
    }

    /** Permissões efetivas: a união das permissões dos papéis. */
    @Transactional(readOnly = true)
    public Set<Permissao> permissoesDe(Collection<UUID> papelIds) {
        Set<Permissao> permissoes = EnumSet.noneOf(Permissao.class);
        papeis.findAllById(papelIds).forEach(p -> permissoes.addAll(p.getPermissoes()));
        return permissoes;
    }

    @Transactional(readOnly = true)
    public boolean todosExistem(Collection<UUID> papelIds) {
        return papeis.findAllById(papelIds).size() == Set.copyOf(papelIds).size();
    }

    private Papel buscar(UUID id) {
        return papeis.findById(id)
                .orElseThrow(
                        () -> new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Papel não encontrado."));
    }

    private void exigirNomeLivre(String nome, UUID id) {
        if (papeis.existsByNomeIgnoreCaseAndIdNot(nome.strip(), id == null ? new UUID(0, 0) : id)) {
            throw new ErroNegocioException(CodigoErro.NOME_EM_USO, "Já existe um papel com esse nome.");
        }
    }

    static com.suxberger.erp.contrato.acesso.Papel paraDto(Papel papel) {
        return new com.suxberger.erp.contrato.acesso.Papel(
                papel.getId(), papel.getNome(), papel.getPermissoes(), papel.isDeSistema());
    }
}
