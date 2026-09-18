package com.suxberger.erp.terminal.telas.producao;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.producao.DestinoSobra;
import com.suxberger.erp.contrato.producao.LancamentoProducao;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.ProducaoDoDia;
import com.suxberger.erp.contrato.producao.RegistrarProducao;
import com.suxberger.erp.contrato.producao.RegistrarSobra;
import com.suxberger.erp.contrato.producao.Sobra;
import com.suxberger.erp.terminal.conexao.ExecucaoResiliente;
import com.suxberger.erp.terminal.telas.caixa.PedidoDeAutorizacao;
import com.suxberger.erp.terminal.ui.Formatos;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Produção do dia (kg por preparação, que baixam os insumos) e sobras por cuba. Lançamento errado é cancelado com o
 * PIN da gerência; sobra errada é excluída.
 */
public class ProducaoDoDiaViewModel {

    private final ServicoDeProducao servico;
    private final Tarefas tarefas;
    private final ExecucaoResiliente resiliente;
    private final TratamentoDeErros erros;
    private final Supplier<UUID> novaChave;
    private final Predicate<Permissao> tenho;
    private final PedidoDeAutorizacao autorizacao;
    private final Clock relogio;

    private final ObjectProperty<LocalDate> data = new SimpleObjectProperty<>();
    private final ObservableList<Preparacao> preparacoes = FXCollections.observableArrayList();
    private final ObservableList<LancamentoProducao> lancamentos = FXCollections.observableArrayList();
    private final ObservableList<Sobra> sobras = FXCollections.observableArrayList();
    private final ObservableList<ProducaoDoDia.PorPreparacao> porPreparacao = FXCollections.observableArrayList();
    private final StringProperty mensagem = new SimpleStringProperty("");

    public ProducaoDoDiaViewModel(
            ServicoDeProducao servico,
            Tarefas tarefas,
            ExecucaoResiliente resiliente,
            TratamentoDeErros erros,
            Supplier<UUID> novaChave,
            Predicate<Permissao> tenho,
            PedidoDeAutorizacao autorizacao,
            Clock relogio) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.resiliente = resiliente;
        this.erros = erros;
        this.novaChave = novaChave;
        this.tenho = tenho;
        this.autorizacao = autorizacao;
        this.relogio = relogio;
        data.set(LocalDate.now(relogio));
    }

    public void carregar() {
        LocalDate dia = data.get() == null ? LocalDate.now(relogio) : data.get();
        tarefas.executar(
                () -> new Dados(servico.dia(dia), servico.preparacoes()),
                dados -> {
                    lancamentos.setAll(dados.dia().lancamentos());
                    sobras.setAll(dados.dia().sobras());
                    porPreparacao.setAll(dados.dia().porPreparacao());
                    preparacoes.setAll(dados.preparacoes().stream()
                            .filter(Preparacao::ativa)
                            .toList());
                },
                this::falhou);
    }

    public void produzir(Preparacao preparacao, String kg) {
        if (preparacao == null) {
            mensagem.set("Escolha a preparação.");
            return;
        }
        Optional<BigDecimal> quantidade = positivo(kg, "Informe quantos kg foram produzidos.");
        if (quantidade.isEmpty()) {
            return;
        }
        RegistrarProducao pedido = new RegistrarProducao(data.get(), preparacao.id(), quantidade.get());
        UUID chave = novaChave.get();
        tarefas.executar(
                () -> resiliente.executar(() -> servico.produzir(pedido, chave)),
                lancado -> {
                    mensagem.set("Produção lançada: " + Formatos.quantidade(lancado.kg(), "kg") + " de "
                            + lancado.preparacao() + " (custo " + Formatos.dinheiro(lancado.custo()) + ").");
                    carregar();
                },
                this::falhou);
    }

    public void cancelar(LancamentoProducao lancamento, String motivo) {
        if (lancamento.cancelado()) {
            mensagem.set("Este lançamento já foi cancelado.");
            return;
        }
        if (motivo == null || motivo.isBlank()) {
            mensagem.set("Informe o motivo do cancelamento.");
            return;
        }
        Optional<Optional<String>> autorizador = tenho.test(Permissao.GERENCIAR_ESTOQUE)
                ? Optional.of(Optional.empty())
                : autorizacao.pedirPin("Cancelar lançamento de produção").map(Optional::of);
        autorizador.ifPresent(pin -> tarefas.executar(
                () -> servico.cancelar(lancamento.id(), motivo.strip(), pin),
                cancelado -> {
                    mensagem.set("Lançamento cancelado; os insumos voltaram ao estoque.");
                    carregar();
                },
                this::falhou));
    }

    public void sobra(Preparacao preparacao, String cuba, String kg, DestinoSobra destino) {
        if (preparacao == null) {
            mensagem.set("Escolha a preparação.");
            return;
        }
        if (cuba == null || cuba.isBlank()) {
            mensagem.set("Identifique a cuba.");
            return;
        }
        if (destino == null) {
            mensagem.set("Escolha o destino da sobra.");
            return;
        }
        Optional<BigDecimal> quantidade = positivo(kg, "Informe o peso da sobra.");
        if (quantidade.isEmpty()) {
            return;
        }
        RegistrarSobra pedido =
                new RegistrarSobra(data.get(), preparacao.id(), cuba.strip(), quantidade.get(), destino);
        UUID chave = novaChave.get();
        tarefas.executar(
                () -> resiliente.executar(() -> servico.sobra(pedido, chave)),
                registrada -> {
                    mensagem.set("Sobra registrada: " + registrada.cuba() + ", "
                            + Formatos.quantidade(registrada.kg(), "kg") + " de " + registrada.preparacao() + ".");
                    carregar();
                },
                this::falhou);
    }

    public void excluir(Sobra sobra) {
        tarefas.executar(
                () -> {
                    servico.excluirSobra(sobra.id());
                    return sobra;
                },
                excluida -> {
                    mensagem.set("Sobra da " + excluida.cuba() + " excluída.");
                    carregar();
                },
                this::falhou);
    }

    private Optional<BigDecimal> positivo(String texto, String seVazio) {
        if (texto == null || texto.isBlank()) {
            mensagem.set(seVazio);
            return Optional.empty();
        }
        try {
            BigDecimal valor = Formatos.lerQuantidade(texto);
            if (valor.signum() <= 0) {
                mensagem.set(seVazio);
                return Optional.empty();
            }
            return Optional.of(valor);
        } catch (IllegalArgumentException e) {
            mensagem.set(e.getMessage());
            return Optional.empty();
        }
    }

    private void falhou(Throwable erro) {
        erros.tratar(erro).ifPresent(mensagem::set);
    }

    public ObjectProperty<LocalDate> dataProperty() {
        return data;
    }

    public ObservableList<Preparacao> preparacoes() {
        return preparacoes;
    }

    public ObservableList<LancamentoProducao> lancamentos() {
        return lancamentos;
    }

    public ObservableList<Sobra> sobras() {
        return sobras;
    }

    public ObservableList<ProducaoDoDia.PorPreparacao> porPreparacao() {
        return porPreparacao;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    private record Dados(ProducaoDoDia dia, List<Preparacao> preparacoes) {}
}
