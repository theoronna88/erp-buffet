package com.suxberger.erp.servidor.vendas.dominio;

import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Comanda: consumo de um cliente durante a visita (raiz do agregado de vendas). As invariantes ficam aqui, não em
 * controllers ou serviços (seção 10.3 do plano). Qualquer alteração incrementa a versão (bloqueio otimista).
 */
@Entity
@Table(name = "vendas_comanda")
public class Comanda extends EntidadeBase {

    public static final int NUMERO_MAXIMO = 99_999;
    static final int QUANTIDADE_MAXIMA = 999;

    @Column(nullable = false)
    private int numero;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusComanda status;

    @Column(nullable = false)
    private Instant abertaEm;

    @Column(nullable = false)
    private UUID abertaPorOperadorId;

    private Instant fechadaEm;
    private UUID fechadaPorOperadorId;
    private UUID terminalFechamentoId;

    @Column(nullable = false)
    private Dinheiro desconto = Dinheiro.ZERO;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "comanda_id", nullable = false)
    @OrderBy("lancadoEm")
    private List<ItemComanda> itens = new ArrayList<>();

    protected Comanda() {}

    private Comanda(int numero, Autor autor, Instant quando) {
        this.numero = numero;
        this.status = StatusComanda.ABERTA;
        this.abertaEm = quando;
        this.abertaPorOperadorId = autor.operadorId();
    }

    public static Comanda abrir(int numero, Autor autor, Instant quando) {
        if (numero < 1 || numero > NUMERO_MAXIMO) {
            throw new ErroNegocioException(
                    CodigoErro.REQUISICAO_INVALIDA, "Número de comanda inválido: " + numero + ".");
        }
        return new Comanda(numero, autor, quando);
    }

    /** Invariantes 1 a 3: comanda aberta, produto por quilo ativo, peso acima do mínimo; valor calculado no item. */
    public ItemComanda lancarPesagem(
            ProdutoParaLancamento produto, Peso peso, Peso minimo, Autor autor, Instant quando) {
        exigirAberta();
        exigirProduto(produto, TipoProduto.POR_QUILO, "A pesagem exige um produto por quilo ativo.");
        if (peso.menorQue(minimo)) {
            throw new ErroNegocioException(
                    CodigoErro.PESO_ABAIXO_DO_MINIMO, "Peso " + peso + " abaixo do mínimo de " + minimo + ".");
        }
        ItemComanda item = ItemComanda.pesado(produto.id(), produto.nome(), produto.preco(), peso, autor, quando);
        itens.add(item);
        return item;
    }

    public ItemComanda lancarItem(ProdutoParaLancamento produto, int quantidade, Autor autor, Instant quando) {
        exigirAberta();
        exigirProduto(produto, TipoProduto.UNITARIO, "Este produto é vendido por quilo: use a balança.");
        if (quantidade < 1 || quantidade > QUANTIDADE_MAXIMA) {
            throw new ErroNegocioException(CodigoErro.REQUISICAO_INVALIDA, "Quantidade inválida: " + quantidade + ".");
        }
        ItemComanda item =
                ItemComanda.unitario(produto.id(), produto.nome(), produto.preco(), quantidade, autor, quando);
        itens.add(item);
        return item;
    }

    /** Soma dos itens não cancelados. */
    public Dinheiro subtotal() {
        return itens.stream()
                .filter(i -> !i.isCancelado())
                .map(ItemComanda::getValorTotal)
                .reduce(Dinheiro.ZERO, Dinheiro::mais);
    }

    public Dinheiro total() {
        return subtotal().menos(desconto);
    }

    void exigirAberta() {
        if (status != StatusComanda.ABERTA) {
            throw new ErroNegocioException(CodigoErro.COMANDA_NAO_ABERTA, "A comanda " + numero + " não está aberta.");
        }
    }

    private static void exigirProduto(ProdutoParaLancamento produto, TipoProduto tipo, String mensagem) {
        if (!produto.ativo() || produto.tipo() != tipo) {
            throw new ErroNegocioException(CodigoErro.PRODUTO_INVALIDO, mensagem);
        }
    }

    public int getNumero() {
        return numero;
    }

    public StatusComanda getStatus() {
        return status;
    }

    public Instant getAbertaEm() {
        return abertaEm;
    }

    public UUID getAbertaPorOperadorId() {
        return abertaPorOperadorId;
    }

    public Dinheiro getDesconto() {
        return desconto;
    }

    public List<ItemComanda> getItens() {
        return Collections.unmodifiableList(itens);
    }

    Instant getFechadaEm() {
        return fechadaEm;
    }

    UUID getFechadaPorOperadorId() {
        return fechadaPorOperadorId;
    }

    UUID getTerminalFechamentoId() {
        return terminalFechamentoId;
    }
}
