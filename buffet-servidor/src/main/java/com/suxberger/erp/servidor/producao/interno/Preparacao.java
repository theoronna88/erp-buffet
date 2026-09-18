package com.suxberger.erp.servidor.producao.interno;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Preparação do buffet com a ficha técnica: os insumos de uma receita e quanto ela rende em kg. As invariantes da
 * ficha (ao menos um insumo, sem repetição, rendimento positivo) ficam aqui.
 */
@Entity
@Table(name = "producao_preparacao")
class Preparacao extends EntidadeBase {

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private BigDecimal rendimentoKg;

    @Column(nullable = false)
    private boolean ativa;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "producao_ficha_item", joinColumns = @JoinColumn(name = "preparacao_id"))
    private List<ItemDaFicha> itens = new ArrayList<>();

    protected Preparacao() {}

    Preparacao(SalvarPreparacao dados) {
        alterar(dados);
    }

    void alterar(SalvarPreparacao dados) {
        if (dados.itens().isEmpty()) {
            throw invalida("A ficha técnica precisa de ao menos um insumo.");
        }
        Set<UUID> vistos = new HashSet<>();
        for (SalvarPreparacao.Item item : dados.itens()) {
            if (!vistos.add(item.insumoId())) {
                throw invalida("Um insumo aparece duas vezes na ficha: some as quantidades numa linha só.");
            }
            if (item.quantidade().signum() <= 0) {
                throw invalida("A quantidade de cada insumo precisa ser maior que zero.");
            }
        }
        if (dados.rendimentoKg().signum() <= 0) {
            throw invalida("O rendimento precisa ser maior que zero.");
        }
        nome = dados.nome().strip();
        rendimentoKg = dados.rendimentoKg().setScale(3, RoundingMode.HALF_UP);
        ativa = dados.ativa();
        itens.clear();
        dados.itens()
                .forEach(i ->
                        itens.add(new ItemDaFicha(i.insumoId(), i.quantidade().setScale(3, RoundingMode.HALF_UP))));
    }

    /** Custo de uma receita com os custos médios informados (R$ por unidade do insumo). */
    BigDecimal custoReceita(Map<UUID, BigDecimal> custoMedio) {
        return itens.stream()
                .map(i -> i.quantidade().multiply(custoMedio.getOrDefault(i.insumoId(), BigDecimal.ZERO)))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    BigDecimal custoPorKg(Map<UUID, BigDecimal> custoMedio) {
        BigDecimal receita = itens.stream()
                .map(i -> i.quantidade().multiply(custoMedio.getOrDefault(i.insumoId(), BigDecimal.ZERO)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return receita.divide(rendimentoKg, 4, RoundingMode.HALF_UP);
    }

    /**
     * Insumos consumidos para produzir {@code kg} desta preparação: cada quantidade da ficha × kg ÷ rendimento (3
     * casas), na ordem da ficha.
     */
    Map<UUID, BigDecimal> consumoPara(BigDecimal kg) {
        Map<UUID, BigDecimal> consumo = new LinkedHashMap<>();
        for (ItemDaFicha item : itens) {
            consumo.put(item.insumoId(), item.quantidade().multiply(kg).divide(rendimentoKg, 3, RoundingMode.HALF_UP));
        }
        return consumo;
    }

    String getNome() {
        return nome;
    }

    BigDecimal getRendimentoKg() {
        return rendimentoKg;
    }

    boolean isAtiva() {
        return ativa;
    }

    List<ItemDaFicha> getItens() {
        return List.copyOf(itens);
    }

    private static ErroNegocioException invalida(String mensagem) {
        return new ErroNegocioException(CodigoErro.FICHA_TECNICA_INVALIDA, mensagem);
    }
}
