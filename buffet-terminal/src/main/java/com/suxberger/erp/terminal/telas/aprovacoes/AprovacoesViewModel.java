package com.suxberger.erp.terminal.telas.aprovacoes;

import com.suxberger.erp.contrato.financeiro.AprovarFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.FechamentoAguardando;
import com.suxberger.erp.contrato.financeiro.ValorPorForma;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.terminal.ui.Formatos;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Aprovações de caixa: o gerente decide, de qualquer terminal, o fechamento que não bateu. O terminal do caixa é
 * avisado, imprime o relatório e libera a tela.
 */
public class AprovacoesViewModel {

    private final ServicoDeAprovacoes servico;
    private final Tarefas tarefas;
    private final TratamentoDeErros erros;

    private final ObservableList<FechamentoAguardando> aguardando = FXCollections.observableArrayList();
    private final ObjectProperty<FechamentoAguardando> selecionado = new SimpleObjectProperty<>();
    private final StringProperty mensagem = new SimpleStringProperty("");

    public AprovacoesViewModel(ServicoDeAprovacoes servico, Tarefas tarefas, TratamentoDeErros erros) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.erros = erros;
    }

    public void carregar() {
        tarefas.executar(
                servico::aguardando,
                lista -> {
                    FechamentoAguardando antes = selecionado.get();
                    aguardando.setAll(lista);
                    selecionado.set(
                            antes == null
                                    ? null
                                    : lista.stream()
                                            .filter(f -> f.sessao()
                                                    .id()
                                                    .equals(antes.sessao().id()))
                                            .findFirst()
                                            .orElse(null));
                },
                this::falhou);
    }

    public void aprovar(String justificativa) {
        decidir(DecisaoFechamentoCaixa.APROVADO, justificativa, List.of());
    }

    public void corrigir(String parecer, Map<FormaPagamento, String> contagem) {
        List<ValorPorForma> contado = new ArrayList<>();
        for (Map.Entry<FormaPagamento, String> entrada : contagem.entrySet()) {
            String texto = entrada.getValue();
            try {
                contado.add(new ValorPorForma(
                        entrada.getKey(),
                        texto == null || texto.isBlank() ? Formatos.lerValor("0") : Formatos.lerValor(texto)));
            } catch (IllegalArgumentException e) {
                mensagem.set(e.getMessage());
                return;
            }
        }
        decidir(DecisaoFechamentoCaixa.CORRIGIDO, parecer, contado);
    }

    private void decidir(DecisaoFechamentoCaixa decisao, String parecer, List<ValorPorForma> contado) {
        FechamentoAguardando fechamento = selecionado.get();
        if (fechamento == null) {
            mensagem.set("Escolha um fechamento na lista.");
            return;
        }
        if (parecer == null || parecer.isBlank()) {
            mensagem.set(
                    decisao == DecisaoFechamentoCaixa.APROVADO
                            ? "Escreva a justificativa da aprovação."
                            : "Escreva o parecer do que foi feito.");
            return;
        }
        AprovarFechamentoCaixa pedido = new AprovarFechamentoCaixa(decisao, parecer.strip(), contado);
        tarefas.executar(
                () -> servico.decidir(fechamento.sessao().id(), pedido),
                conferencia -> {
                    selecionado.set(null);
                    mensagem.set((decisao == DecisaoFechamentoCaixa.APROVADO
                                    ? "Fechamento aprovado"
                                    : "Fechamento corrigido")
                            + " (" + fechamento.terminal() + ", " + fechamento.operador()
                            + "). O relatório sai na impressora do caixa.");
                    carregar();
                },
                this::falhou);
    }

    private void falhou(Throwable erro) {
        erros.tratar(erro).ifPresent(mensagem::set);
    }

    public ObservableList<FechamentoAguardando> aguardando() {
        return aguardando;
    }

    public ObjectProperty<FechamentoAguardando> selecionadoProperty() {
        return selecionado;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }
}
