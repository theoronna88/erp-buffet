package com.suxberger.erp.terminal.telas.producao;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.terminal.ui.Formatos;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** Edição da preparação e da ficha técnica, com o custo estimado pelo custo médio atual. */
public class FormularioDeFicha {

    /** Linha da ficha em edição. */
    public record Linha(Insumo insumo, BigDecimal quantidade) {

        public BigDecimal custo() {
            return quantidade.multiply(insumo.custoMedio()).setScale(2, RoundingMode.HALF_UP);
        }
    }

    public final StringProperty nome = new SimpleStringProperty("");
    public final StringProperty rendimentoKg = new SimpleStringProperty("");
    public final BooleanProperty ativa = new SimpleBooleanProperty(true);
    public final ObservableList<Linha> linhas = FXCollections.observableArrayList();

    private Optional<UUID> id = Optional.empty();

    public Optional<UUID> id() {
        return id;
    }

    public void carregar(Preparacao preparacao, List<Insumo> insumos) {
        Map<UUID, Insumo> porId = insumos.stream().collect(Collectors.toMap(Insumo::id, Function.identity()));
        id = Optional.of(preparacao.id());
        nome.set(preparacao.nome());
        rendimentoKg.set(preparacao.rendimentoKg().toPlainString().replace('.', ','));
        ativa.set(preparacao.ativa());
        linhas.setAll(preparacao.itens().stream()
                .filter(i -> porId.containsKey(i.insumoId()))
                .map(i -> new Linha(porId.get(i.insumoId()), i.quantidade()))
                .toList());
    }

    /**
     * Acrescenta o insumo; se já estiver na ficha, soma a quantidade.
     *
     * @throws IllegalArgumentException com a mensagem ao operador
     */
    public void adicionar(Insumo insumo, String quantidade) {
        if (insumo == null) {
            throw new IllegalArgumentException("Escolha o insumo.");
        }
        BigDecimal qtd = Formatos.lerQuantidade(quantidade);
        if (qtd.signum() <= 0) {
            throw new IllegalArgumentException("A quantidade precisa ser maior que zero.");
        }
        for (int i = 0; i < linhas.size(); i++) {
            if (linhas.get(i).insumo().id().equals(insumo.id())) {
                linhas.set(i, new Linha(insumo, linhas.get(i).quantidade().add(qtd)));
                return;
            }
        }
        linhas.add(new Linha(insumo, qtd));
    }

    /** Custo estimado por kg (vazio se o rendimento ainda não for um número positivo). */
    public Optional<BigDecimal> custoPorKg() {
        try {
            BigDecimal rendimento = Formatos.lerQuantidade(rendimentoKg.get());
            if (rendimento.signum() <= 0) {
                return Optional.empty();
            }
            BigDecimal receita = linhas.stream()
                    .map(l -> l.quantidade().multiply(l.insumo().custoMedio()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return Optional.of(receita.divide(rendimento, 4, RoundingMode.HALF_UP));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** @throws IllegalArgumentException com a mensagem ao operador */
    public SalvarPreparacao paraSalvar() {
        if (nome.get() == null || nome.get().isBlank()) {
            throw new IllegalArgumentException("Informe o nome da preparação.");
        }
        BigDecimal rendimento = Formatos.lerQuantidade(rendimentoKg.get());
        if (rendimento.signum() <= 0) {
            throw new IllegalArgumentException("Informe quantos kg a receita rende.");
        }
        if (linhas.isEmpty()) {
            throw new IllegalArgumentException("Acrescente ao menos um insumo à ficha.");
        }
        return new SalvarPreparacao(
                nome.get().strip(),
                rendimento,
                ativa.get(),
                linhas.stream()
                        .map(l -> new SalvarPreparacao.Item(l.insumo().id(), l.quantidade()))
                        .toList());
    }
}
