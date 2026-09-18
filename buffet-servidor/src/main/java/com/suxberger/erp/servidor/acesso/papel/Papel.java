package com.suxberger.erp.servidor.acesso.papel;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "acesso_papel")
public class Papel extends EntidadeBase {

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private boolean deSistema;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "acesso_papel_permissao", joinColumns = @JoinColumn(name = "papel_id"))
    @Column(name = "permissao", nullable = false)
    @Enumerated(EnumType.STRING)
    private Set<Permissao> permissoes = new HashSet<>();

    protected Papel() {}

    public Papel(String nome, Set<Permissao> permissoes) {
        alterar(nome, permissoes);
    }

    public void alterar(String nome, Set<Permissao> permissoes) {
        this.nome = nome.strip();
        this.permissoes.clear();
        this.permissoes.addAll(permissoes);
    }

    public String getNome() {
        return nome;
    }

    public boolean isDeSistema() {
        return deSistema;
    }

    public Set<Permissao> getPermissoes() {
        return permissoes.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(EnumSet.copyOf(permissoes));
    }
}
