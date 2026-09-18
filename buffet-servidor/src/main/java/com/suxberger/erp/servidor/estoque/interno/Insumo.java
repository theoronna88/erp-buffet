package com.suxberger.erp.servidor.estoque.interno;

import com.suxberger.erp.contrato.estoque.SalvarInsumo;
import com.suxberger.erp.contrato.estoque.Unidade;
import com.suxberger.erp.servidor.estoque.InsumoParaFicha;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Insumo com saldo e custo médio ponderado. Saldo e custo só mudam por entrada, baixa de produção e inventário, e
 * cada mudança devolve o valor movimentado para o extrato.
 */
@Entity
@Table(name = "estoque_insumo")
class Insumo extends EntidadeBase {

    static final int ESCALA_QUANTIDADE = 3;
    static final int ESCALA_CUSTO = 4;

    @Column(nullable = false)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Unidade unidade;

    @Column(nullable = false)
    private BigDecimal estoqueMinimo;

    @Column(nullable = false)
    private BigDecimal saldo = zero();

    @Column(nullable = false)
    private BigDecimal custoMedio = BigDecimal.ZERO.setScale(ESCALA_CUSTO);

    @Column(nullable = false)
    private boolean ativo;

    protected Insumo() {}

    Insumo(SalvarInsumo dados) {
        nome = dados.nome().strip();
        unidade = dados.unidade();
        estoqueMinimo = quantidade(dados.estoqueMinimo());
        ativo = dados.ativo();
    }

    void alterar(SalvarInsumo dados) {
        nome = dados.nome().strip();
        unidade = dados.unidade();
        estoqueMinimo = quantidade(dados.estoqueMinimo());
        ativo = dados.ativo();
    }

    /**
     * Entrada: custo médio = (saldo × custo + valor pago) ÷ (saldo + quantidade). Com saldo zerado ou negativo, o custo
     * passa a ser o da própria entrada (não há estoque bom para ponderar).
     *
     * @return o valor da entrada
     */
    BigDecimal entrada(BigDecimal quantidade, BigDecimal valorTotal) {
        BigDecimal qtd = quantidade(quantidade);
        BigDecimal novoSaldo = saldo.add(qtd);
        custoMedio = saldo.signum() <= 0
                ? valorTotal.divide(qtd, ESCALA_CUSTO, RoundingMode.HALF_UP)
                : saldo.multiply(custoMedio).add(valorTotal).divide(novoSaldo, ESCALA_CUSTO, RoundingMode.HALF_UP);
        saldo = novoSaldo;
        return valorTotal.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Baixa ao custo médio. O saldo pode ficar negativo: a produção não espera a entrada ser lançada.
     *
     * @return o valor baixado (positivo)
     */
    BigDecimal baixar(BigDecimal quantidade) {
        BigDecimal qtd = quantidade(quantidade);
        saldo = saldo.subtract(qtd);
        return qtd.multiply(custoMedio).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Inventário: o saldo passa a ser o contado.
     *
     * @return a diferença (contado − saldo anterior)
     */
    BigDecimal ajustar(BigDecimal contado) {
        BigDecimal novo = quantidade(contado);
        BigDecimal diferenca = novo.subtract(saldo);
        saldo = novo;
        return diferenca;
    }

    BigDecimal valorDe(BigDecimal quantidade) {
        return quantidade.multiply(custoMedio).setScale(2, RoundingMode.HALF_UP);
    }

    String getNome() {
        return nome;
    }

    Unidade getUnidade() {
        return unidade;
    }

    BigDecimal getSaldo() {
        return saldo;
    }

    BigDecimal getCustoMedio() {
        return custoMedio;
    }

    com.suxberger.erp.contrato.estoque.Insumo paraDto() {
        return new com.suxberger.erp.contrato.estoque.Insumo(
                getId(), nome, unidade, estoqueMinimo, saldo, custoMedio, ativo);
    }

    InsumoParaFicha paraFicha() {
        return new InsumoParaFicha(getId(), nome, unidade, custoMedio, ativo);
    }

    private static BigDecimal quantidade(BigDecimal valor) {
        return valor.setScale(ESCALA_QUANTIDADE, RoundingMode.HALF_UP);
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(ESCALA_QUANTIDADE);
    }
}
