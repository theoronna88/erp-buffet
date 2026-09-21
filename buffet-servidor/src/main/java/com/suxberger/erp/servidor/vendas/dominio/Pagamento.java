package com.suxberger.erp.servidor.vendas.dominio;

import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.servidor.plataforma.Uuids;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Pagamento registrado na comanda. {@code valor} é o que abate da conta; em dinheiro, {@code valorRecebido} é o que o
 * cliente entregou, e a diferença é o troco (invariante 5: troco só em dinheiro).
 *
 * <p>{@code sessaoCaixaId} é a sessão de caixa em que o pagamento foi lançado (nula nos pagamentos anteriores a essa
 * coluna): o financeiro usa para bloquear o fechamento do caixa com a comanda ainda aberta e o dinheiro recebido fora
 * da conferência.
 */
@Entity
@Table(name = "vendas_pagamento")
public class Pagamento {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FormaPagamento forma;

    @Column(nullable = false)
    private Dinheiro valor;

    private Dinheiro valorRecebido;

    @Column(nullable = false)
    private Instant registradoEm;

    @Column(nullable = false)
    private UUID operadorId;

    private UUID sessaoCaixaId;

    protected Pagamento() {}

    Pagamento(
            FormaPagamento forma,
            Dinheiro valor,
            Dinheiro valorRecebido,
            UUID sessaoCaixaId,
            UUID operadorId,
            Instant quando) {
        this.id = Uuids.novo();
        this.forma = forma;
        this.valor = valor;
        this.valorRecebido = valorRecebido;
        this.sessaoCaixaId = sessaoCaixaId;
        this.operadorId = operadorId;
        this.registradoEm = quando;
    }

    public Dinheiro troco() {
        return valorRecebido == null ? Dinheiro.ZERO : valorRecebido.menos(valor);
    }

    public UUID getId() {
        return id;
    }

    public FormaPagamento getForma() {
        return forma;
    }

    public Dinheiro getValor() {
        return valor;
    }

    public Optional<Dinheiro> getValorRecebido() {
        return Optional.ofNullable(valorRecebido);
    }

    public Instant getRegistradoEm() {
        return registradoEm;
    }

    public UUID getOperadorId() {
        return operadorId;
    }

    public Optional<UUID> getSessaoCaixaId() {
        return Optional.ofNullable(sessaoCaixaId);
    }
}
