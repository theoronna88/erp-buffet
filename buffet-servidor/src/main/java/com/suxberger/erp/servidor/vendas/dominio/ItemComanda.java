package com.suxberger.erp.servidor.vendas.dominio;

import com.suxberger.erp.contrato.vendas.TipoItem;
import com.suxberger.erp.servidor.plataforma.Uuids;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Item da comanda. Guarda uma cópia da descrição e do preço vigentes no lançamento: mudar o produto depois não
 * altera itens já lançados. O valor é calculado aqui, em um único lugar; nunca é aceito de fora.
 */
@Entity
@Table(name = "vendas_item_comanda")
public class ItemComanda {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoItem tipo;

    @Column(nullable = false)
    private UUID produtoId;

    @Column(nullable = false)
    private String descricao;

    private Peso pesoGramas;
    private Dinheiro precoKg;
    private Integer quantidade;
    private Dinheiro precoUnitario;

    @Column(nullable = false)
    private Dinheiro valorTotal;

    @Column(nullable = false)
    private Instant lancadoEm;

    @Column(nullable = false)
    private UUID operadorId;

    @Column(nullable = false)
    private UUID terminalId;

    @Column(nullable = false)
    private boolean cancelado;

    private Instant canceladoEm;
    private UUID canceladoPorOperadorId;
    private UUID autorizadoPorOperadorId;
    private String motivoCancelamento;

    protected ItemComanda() {}

    private ItemComanda(TipoItem tipo, UUID produtoId, String descricao, Autor autor, Instant quando) {
        this.id = Uuids.novo();
        this.tipo = tipo;
        this.produtoId = produtoId;
        this.descricao = descricao;
        this.operadorId = autor.operadorId();
        this.terminalId = autor.terminalId();
        this.lancadoEm = quando;
    }

    static ItemComanda pesado(
            UUID produtoId, String descricao, Dinheiro precoKg, Peso peso, Autor autor, Instant quando) {
        ItemComanda item = new ItemComanda(TipoItem.PESADO, produtoId, descricao, autor, quando);
        item.pesoGramas = peso;
        item.precoKg = precoKg;
        item.valorTotal = valorPesado(precoKg, peso);
        return item;
    }

    static ItemComanda unitario(
            UUID produtoId, String descricao, Dinheiro precoUnitario, int quantidade, Autor autor, Instant quando) {
        ItemComanda item = new ItemComanda(TipoItem.UNITARIO, produtoId, descricao, autor, quando);
        item.quantidade = quantidade;
        item.precoUnitario = precoUnitario;
        item.valorTotal = precoUnitario.vezes(quantidade);
        return item;
    }

    /**
     * Regra única do valor do item pesado (seção 9.2): preço por quilo × gramas ÷ 1000, com 2 casas
     * {@code HALF_UP}. [A CONFIRMAR na fase fiscal] se a validação da SEFAZ exige outra regra.
     */
    static Dinheiro valorPesado(Dinheiro precoKg, Peso peso) {
        return new Dinheiro(precoKg.valor()
                .multiply(BigDecimal.valueOf(peso.gramas()))
                .divide(BigDecimal.valueOf(1000), 2, RoundingMode.HALF_UP));
    }

    void cancelar(String motivo, UUID operadorId, Optional<UUID> autorizadorId, Instant quando) {
        this.cancelado = true;
        this.canceladoEm = quando;
        this.motivoCancelamento = motivo;
        this.canceladoPorOperadorId = operadorId;
        this.autorizadoPorOperadorId = autorizadorId.orElse(null);
    }

    public UUID getId() {
        return id;
    }

    public TipoItem getTipo() {
        return tipo;
    }

    public UUID getProdutoId() {
        return produtoId;
    }

    public String getDescricao() {
        return descricao;
    }

    public Optional<Peso> getPeso() {
        return Optional.ofNullable(pesoGramas);
    }

    public Optional<Dinheiro> getPrecoKg() {
        return Optional.ofNullable(precoKg);
    }

    public Optional<Integer> getQuantidade() {
        return Optional.ofNullable(quantidade);
    }

    public Optional<Dinheiro> getPrecoUnitario() {
        return Optional.ofNullable(precoUnitario);
    }

    public Dinheiro getValorTotal() {
        return valorTotal;
    }

    public Instant getLancadoEm() {
        return lancadoEm;
    }

    public UUID getOperadorId() {
        return operadorId;
    }

    public UUID getTerminalId() {
        return terminalId;
    }

    public boolean isCancelado() {
        return cancelado;
    }

    public Optional<String> getMotivoCancelamento() {
        return Optional.ofNullable(motivoCancelamento);
    }

    public Optional<UUID> getAutorizadoPorOperadorId() {
        return Optional.ofNullable(autorizadoPorOperadorId);
    }
}
