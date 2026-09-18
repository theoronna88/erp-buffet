package com.suxberger.erp.terminal.telas.estoque;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.estoque.MovimentoEstoque;
import com.suxberger.erp.contrato.estoque.RegistrarEntrada;
import com.suxberger.erp.contrato.estoque.RegistrarInventario;
import com.suxberger.erp.contrato.estoque.SalvarInsumo;
import com.suxberger.erp.contrato.estoque.Unidade;
import com.suxberger.erp.terminal.conexao.ExecucaoResiliente;
import com.suxberger.erp.terminal.ui.Formatos;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.ObjectBinding;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Estoque: insumos com saldo e custo médio, entradas (recalculam o custo), inventário (ajusta o saldo) e o extrato.
 * Entradas e inventário levam chave de idempotência: repetir depois de uma queda não lança duas vezes.
 */
public class EstoqueViewModel {

    private final ServicoDeEstoque servico;
    private final Tarefas tarefas;
    private final ExecucaoResiliente resiliente;
    private final TratamentoDeErros erros;
    private final Supplier<UUID> novaChave;

    private final ObservableList<Insumo> insumos = FXCollections.observableArrayList();
    private final StringProperty mensagem = new SimpleStringProperty("");
    private final ObjectBinding<BigDecimal> valorEmEstoque = Bindings.createObjectBinding(
            () -> insumos.stream().map(Insumo::valorEmEstoque).reduce(BigDecimal.ZERO, BigDecimal::add), insumos);

    public EstoqueViewModel(
            ServicoDeEstoque servico,
            Tarefas tarefas,
            ExecucaoResiliente resiliente,
            TratamentoDeErros erros,
            Supplier<UUID> novaChave) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.resiliente = resiliente;
        this.erros = erros;
        this.novaChave = novaChave;
    }

    public void carregar() {
        tarefas.executar(servico::insumos, (List<Insumo> lista) -> insumos.setAll(lista), this::falhou);
    }

    public void salvarInsumo(Optional<UUID> id, String nome, Unidade unidade, String minimo, boolean ativo) {
        if (nome == null || nome.isBlank()) {
            mensagem.set("Informe o nome do insumo.");
            return;
        }
        if (unidade == null) {
            mensagem.set("Escolha a unidade.");
            return;
        }
        Optional<BigDecimal> estoqueMinimo = quantidade(minimo == null || minimo.isBlank() ? "0" : minimo);
        if (estoqueMinimo.isEmpty()) {
            return;
        }
        SalvarInsumo dados = new SalvarInsumo(nome.strip(), unidade, estoqueMinimo.get(), ativo);
        tarefas.executar(
                () -> servico.salvarInsumo(id, dados),
                salvo -> {
                    mensagem.set("Insumo \"" + salvo.nome() + "\" salvo.");
                    carregar();
                },
                this::falhou);
    }

    public void entrada(Insumo insumo, String quantidade, String valorTotal, String fornecedor, String documento) {
        Optional<BigDecimal> qtd = quantidade(quantidade);
        if (qtd.isEmpty()) {
            return;
        }
        if (qtd.get().signum() <= 0) {
            mensagem.set("A quantidade da entrada precisa ser maior que zero.");
            return;
        }
        BigDecimal valor;
        try {
            valor = Formatos.lerValor(valorTotal);
        } catch (IllegalArgumentException e) {
            mensagem.set(e.getMessage());
            return;
        }
        RegistrarEntrada entrada = new RegistrarEntrada(
                insumo.id(), qtd.get(), valor, vazioComoNulo(fornecedor), vazioComoNulo(documento));
        UUID chave = novaChave.get();
        tarefas.executar(
                () -> resiliente.executar(() -> servico.entrada(entrada, chave)),
                atualizado -> {
                    mensagem.set("Entrada de "
                            + Formatos.quantidade(
                                    qtd.get(), atualizado.unidade().sigla()) + " de "
                            + atualizado.nome() + ". Custo médio: " + Formatos.custo(atualizado.custoMedio()) + "/"
                            + atualizado.unidade().sigla() + ".");
                    carregar();
                },
                this::falhou);
    }

    public void inventario(Insumo insumo, String contado, String observacao) {
        Optional<BigDecimal> qtd = quantidade(contado);
        if (qtd.isEmpty()) {
            return;
        }
        if (qtd.get().signum() < 0) {
            mensagem.set("A contagem não pode ser negativa.");
            return;
        }
        RegistrarInventario contagem = new RegistrarInventario(insumo.id(), qtd.get(), vazioComoNulo(observacao));
        UUID chave = novaChave.get();
        tarefas.executar(
                () -> resiliente.executar(() -> servico.inventario(contagem, chave)),
                atualizado -> {
                    BigDecimal diferenca = atualizado.saldo().subtract(insumo.saldo());
                    mensagem.set("Inventário de " + atualizado.nome() + ": saldo "
                            + Formatos.quantidade(
                                    atualizado.saldo(), atualizado.unidade().sigla())
                            + (diferenca.signum() == 0
                                    ? " (sem diferença)."
                                    : " (ajuste de "
                                            + Formatos.quantidade(
                                                    diferenca,
                                                    atualizado.unidade().sigla()) + ")."));
                    carregar();
                },
                this::falhou);
    }

    public void movimentos(Insumo insumo, Consumer<List<MovimentoEstoque>> quandoChegar) {
        tarefas.executar(() -> servico.movimentos(insumo.id()), quandoChegar, this::falhou);
    }

    private Optional<BigDecimal> quantidade(String texto) {
        try {
            return Optional.of(Formatos.lerQuantidade(texto));
        } catch (IllegalArgumentException e) {
            mensagem.set(e.getMessage());
            return Optional.empty();
        }
    }

    private static String vazioComoNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    private void falhou(Throwable erro) {
        erros.tratar(erro).ifPresent(mensagem::set);
    }

    public ObservableList<Insumo> insumos() {
        return insumos;
    }

    public ObjectBinding<BigDecimal> valorEmEstoque() {
        return valorEmEstoque;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }
}
