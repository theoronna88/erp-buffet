package com.suxberger.erp.servidor.catalogo.interno;

import com.suxberger.erp.contrato.catalogo.SalvarProduto;
import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.servidor.catalogo.ProdutoVigente;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Entity
@Table(name = "catalogo_produto")
class Produto extends EntidadeBase {

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private UUID categoriaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoProduto tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal preco;

    private String codigoBarras;

    @Column(nullable = false)
    private boolean ativo;

    protected Produto() {}

    Produto(SalvarProduto dados) {
        alterar(dados);
    }

    void alterar(SalvarProduto dados) {
        this.nome = dados.nome().strip();
        this.categoriaId = dados.categoriaId();
        this.tipo = dados.tipo();
        this.preco = dados.preco().setScale(2, RoundingMode.HALF_UP);
        this.codigoBarras = dados.codigoBarras() == null || dados.codigoBarras().isBlank()
                ? null
                : dados.codigoBarras().strip();
        this.ativo = dados.ativo();
    }

    boolean isAtivo() {
        return ativo;
    }

    com.suxberger.erp.contrato.catalogo.Produto paraDto() {
        return new com.suxberger.erp.contrato.catalogo.Produto(
                getId(), nome, categoriaId, tipo, preco, codigoBarras, ativo);
    }

    ProdutoVigente vigente() {
        return new ProdutoVigente(getId(), nome, tipo, preco, ativo);
    }
}
