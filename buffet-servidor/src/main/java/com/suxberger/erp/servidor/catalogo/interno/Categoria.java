package com.suxberger.erp.servidor.catalogo.interno;

import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "catalogo_categoria")
class Categoria extends EntidadeBase {

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private int ordem;

    protected Categoria() {}

    Categoria(String nome, int ordem) {
        alterar(nome, ordem);
    }

    void alterar(String nome, int ordem) {
        this.nome = nome.strip();
        this.ordem = ordem;
    }

    com.suxberger.erp.contrato.catalogo.Categoria paraDto() {
        return new com.suxberger.erp.contrato.catalogo.Categoria(getId(), nome, ordem);
    }
}
