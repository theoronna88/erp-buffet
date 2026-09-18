package com.suxberger.erp.servidor.acesso.operador;

import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "acesso_operador")
public class Operador extends EntidadeBase {

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private String pinHash;

    @Column(nullable = false)
    private boolean ativo;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "acesso_operador_papel", joinColumns = @JoinColumn(name = "operador_id"))
    @Column(name = "papel_id", nullable = false)
    private Set<UUID> papeis = new HashSet<>();

    protected Operador() {}

    public Operador(String nome, String pinHash, boolean ativo, Set<UUID> papeis) {
        this.pinHash = pinHash;
        alterar(nome, ativo, papeis);
    }

    public void alterar(String nome, boolean ativo, Set<UUID> papeis) {
        this.nome = nome.strip();
        this.ativo = ativo;
        this.papeis.clear();
        this.papeis.addAll(papeis);
    }

    public void trocarPin(String pinHash) {
        this.pinHash = pinHash;
    }

    public String getNome() {
        return nome;
    }

    public String getPinHash() {
        return pinHash;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Set<UUID> getPapeis() {
        return Set.copyOf(papeis);
    }
}
