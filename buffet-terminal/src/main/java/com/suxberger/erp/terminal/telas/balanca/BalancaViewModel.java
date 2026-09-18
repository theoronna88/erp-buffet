package com.suxberger.erp.terminal.telas.balanca;

import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ItemComanda;
import com.suxberger.erp.contrato.vendas.TipoItem;
import com.suxberger.erp.hardware.balanca.DetectorDePesagem;
import com.suxberger.erp.hardware.balanca.LeituraPeso;
import com.suxberger.erp.terminal.api.ErroApiException;
import com.suxberger.erp.terminal.conexao.ExecucaoResiliente;
import com.suxberger.erp.terminal.hardware.EstadoDispositivo;
import com.suxberger.erp.terminal.ui.Formatos;
import com.suxberger.erp.terminal.ui.Sinalizador;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Pesagem (seção 11.4 do plano). O operador lê a comanda (o leitor digita o número e Enter), o prato vai para a
 * balança e a pesagem é lançada sozinha quando há comanda informada, o peso está estável acima do mínimo e a balança
 * passou por zero desde o último lançamento. Se o prato estabilizar antes da leitura da comanda, a pesagem fica
 * pendente e é lançada quando a comanda for lida (ou descartada se o prato for retirado).
 *
 * <p>Depois de cada pesagem a comanda é limpa: cada prato exige a leitura do cartão, para não lançar o prato de um
 * cliente na comanda do anterior. Tudo roda na thread da interface; o I/O vai para {@link Tarefas}.
 */
public class BalancaViewModel {

    /** Linha da lista de últimos lançamentos deste terminal. */
    public record Lancamento(int numeroComanda, String descricao, String valor, Instant quando) {}

    /** Pesagem lançada, para o ticket. */
    public record PesagemLancada(Comanda comanda, ItemComanda item) {}

    static final int TENTATIVAS_EM_CONFLITO = 3;
    static final int MAXIMO_ULTIMOS = 10;
    private static final Set<String> CONFLITOS =
            Set.of(CodigoErro.COMANDA_ALTERADA.name(), CodigoErro.REGISTRO_ALTERADO.name());

    private final ServicoDeComandas servico;
    private final Tarefas tarefas;
    private final ExecucaoResiliente resiliente;
    private final TratamentoDeErros erros;
    private final Sinalizador sinal;
    private final Supplier<UUID> novaChave;
    private final BiConsumer<PesagemLancada, BalancaViewModel> aoPesar;

    private final StringProperty numeroDigitado = new SimpleStringProperty("");
    private final ObjectProperty<Integer> numeroAtual = new SimpleObjectProperty<>();
    private final ObjectProperty<Comanda> comanda = new SimpleObjectProperty<>();
    private final StringProperty pesoExibido = new SimpleStringProperty(Formatos.peso(0));
    private final StringProperty situacaoPeso = new SimpleStringProperty("—");
    private final BooleanProperty balancaDisponivel = new SimpleBooleanProperty();
    private final StringProperty avisoBalanca = new SimpleStringProperty("");
    private final ObservableList<Produto> produtosPorQuilo = FXCollections.observableArrayList();
    private final ObjectProperty<Produto> produtoPorQuilo = new SimpleObjectProperty<>();
    private final ObservableList<Produto> produtosUnitarios = FXCollections.observableArrayList();
    private final ObservableList<Lancamento> ultimos = FXCollections.observableArrayList();
    private final StringProperty mensagem = new SimpleStringProperty("");
    private final BooleanProperty mensagemDeErro = new SimpleBooleanProperty();
    private final BooleanProperty ocupado = new SimpleBooleanProperty();
    private final BooleanProperty lancamentoAutomatico = new SimpleBooleanProperty(true);
    private final ObjectProperty<Integer> pesagemPendente = new SimpleObjectProperty<>();

    private DetectorDePesagem detector = new DetectorDePesagem(20, 3);
    private int pesoMinimo = 20;

    public BalancaViewModel(
            ServicoDeComandas servico,
            Tarefas tarefas,
            ExecucaoResiliente resiliente,
            TratamentoDeErros erros,
            Sinalizador sinal,
            Supplier<UUID> novaChave,
            BiConsumer<PesagemLancada, BalancaViewModel> aoPesar) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.resiliente = resiliente;
        this.erros = erros;
        this.sinal = sinal;
        this.novaChave = novaChave;
        this.aoPesar = aoPesar;
    }

    // ---- configuração e dados ----

    /** Configuração da balança vinda do servidor (aplicada a quente). */
    public void configurar(Optional<ConfiguracaoBalanca> configuracao, EstadoDispositivo estado) {
        balancaDisponivel.set(estado.pronto() && configuracao.isPresent());
        avisoBalanca.set(
                balancaDisponivel.get()
                        ? ""
                        : estado.situacao() == EstadoDispositivo.Situacao.ERRO
                                ? "Balança com erro: " + estado.descricao()
                                : "Nenhuma balança configurada neste terminal. Itens unitários continuam disponíveis.");
        configuracao.ifPresent(c -> {
            pesoMinimo = c.pesoMinimoGramas();
            detector = new DetectorDePesagem(c.pesoMinimoGramas(), c.leiturasEstaveis());
            lancamentoAutomatico.set(c.lancamentoAutomatico());
        });
        pesagemPendente.set(null);
    }

    public void carregarProdutos() {
        tarefas.executar(servico::produtosAtivos, this::mostrarProdutos, this::falhou);
    }

    void mostrarProdutos(List<Produto> produtos) {
        List<Produto> porQuilo = produtos.stream()
                .filter(p -> p.tipo() == TipoProduto.POR_QUILO)
                .sorted(Comparator.comparing(Produto::nome))
                .toList();
        produtosPorQuilo.setAll(porQuilo);
        produtosUnitarios.setAll(produtos.stream()
                .filter(p -> p.tipo() == TipoProduto.UNITARIO)
                .sorted(Comparator.comparing(Produto::nome))
                .toList());
        Produto selecionado = produtoPorQuilo.get();
        if (selecionado == null || porQuilo.stream().noneMatch(p -> p.id().equals(selecionado.id()))) {
            produtoPorQuilo.set(porQuilo.isEmpty() ? null : porQuilo.getFirst());
        }
    }

    // ---- comanda ----

    /** Enter no campo da comanda (digitado ou lido pelo leitor de código de barras). */
    public void confirmarComanda() {
        String texto = numeroDigitado.get() == null ? "" : numeroDigitado.get().strip();
        numeroDigitado.set("");
        int numero;
        try {
            numero = Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            erro("Número de comanda inválido: \"" + texto + "\".");
            return;
        }
        if (numero < 1 || numero > 99_999) {
            erro("Número de comanda inválido: " + numero + ".");
            return;
        }
        numeroAtual.set(numero);
        comanda.set(null);
        informar("Comanda " + numero + ": coloque o prato na balança.");
        tarefas.executar(
                () -> servico.abertaComNumero(numero),
                aberta -> {
                    if (Integer.valueOf(numero).equals(numeroAtual.get())) {
                        comanda.set(aberta.orElse(null));
                    }
                },
                this::falhou);
        if (pesagemPendente.get() != null && lancamentoAutomatico.get()) {
            lancarPesagem(pesagemPendente.get());
        }
    }

    public void limparComanda() {
        numeroAtual.set(null);
        comanda.set(null);
    }

    /** Outra máquina alterou uma comanda: se for a que está na tela, recarrega. */
    public void comandaAlterada(UUID comandaId) {
        Comanda atual = comanda.get();
        Integer numero = numeroAtual.get();
        if (atual != null && atual.id().equals(comandaId) && numero != null) {
            tarefas.executar(
                    () -> servico.abertaComNumero(numero),
                    aberta -> {
                        if (numero.equals(numeroAtual.get())) {
                            comanda.set(aberta.orElse(null));
                        }
                    },
                    this::falhou);
        }
    }

    // ---- balança ----

    /** Cada leitura da balança (entregue na thread da interface). */
    public void receberLeitura(LeituraPeso leitura) {
        switch (leitura) {
            case LeituraPeso.Estavel(int gramas) -> {
                pesoExibido.set(Formatos.peso(gramas));
                situacaoPeso.set(gramas < pesoMinimo ? "Zero" : "Estável");
                if (gramas < pesoMinimo) {
                    pesagemPendente.set(null);
                }
            }
            case LeituraPeso.Instavel i -> situacaoPeso.set("Instável");
            case LeituraPeso.Negativo n -> {
                situacaoPeso.set("Negativo");
                pesagemPendente.set(null);
            }
            case LeituraPeso.Sobrecarga s -> situacaoPeso.set("Sobrecarga");
            case LeituraPeso.SemResposta s -> situacaoPeso.set("Sem resposta da balança");
        }
        detector.receber(leitura).ifPresent(pronta -> pesagemPronta(pronta.gramas()));
    }

    private void pesagemPronta(int gramas) {
        pesagemPendente.set(gramas);
        if (numeroAtual.get() == null) {
            informar("Leia a comanda para lançar " + Formatos.peso(gramas) + ".");
        } else if (lancamentoAutomatico.get()) {
            lancarPesagem(gramas);
        } else {
            informar("Confirme o lançamento de " + Formatos.peso(gramas) + " na comanda " + numeroAtual.get() + ".");
        }
    }

    /** Botão "Lançar pesagem" (modo com confirmação manual). */
    public void confirmarPesagem() {
        if (pesagemPendente.get() != null && numeroAtual.get() != null) {
            lancarPesagem(pesagemPendente.get());
        }
    }

    private void lancarPesagem(int gramas) {
        Produto produto = produtoPorQuilo.get();
        if (produto == null) {
            erro("Nenhum produto por quilo cadastrado ou selecionado.");
            return;
        }
        if (ocupado.get()) {
            return;
        }
        int numero = numeroAtual.get();
        UUID chave = novaChave.get();
        pesagemPendente.set(null);
        ocupado.set(true);
        tarefas.executar(
                () -> comRetentativa(() -> servico.pesar(numero, produto.id(), gramas, chave)),
                lancada -> {
                    ocupado.set(false);
                    ItemComanda item = ultimaPesagem(lancada, gramas);
                    registrar(numero, Formatos.peso(gramas) + " — " + produto.nome(), item.valorTotal());
                    sucesso("Comanda " + numero + ": " + Formatos.peso(gramas) + " = "
                            + Formatos.dinheiro(item.valorTotal()) + ". Total " + Formatos.dinheiro(lancada.total())
                            + ".");
                    limparComanda();
                    aoPesar.accept(new PesagemLancada(lancada, item), this);
                },
                erro -> {
                    ocupado.set(false);
                    // O prato continua na balança: lendo a comanda certa, a pesagem é lançada.
                    pesagemPendente.set(gramas);
                    falhou(erro);
                });
    }

    // ---- itens unitários ----

    public void lancarItem(Produto produto) {
        Integer numero = numeroAtual.get();
        if (numero == null) {
            erro("Leia a comanda antes de lançar " + produto.nome() + ".");
            return;
        }
        UUID chave = novaChave.get();
        tarefas.executar(
                () -> comRetentativa(() -> servico.lancarItem(numero, produto.id(), 1, chave)),
                lancada -> {
                    comanda.set(lancada);
                    registrar(numero, "1 × " + produto.nome(), produto.preco());
                    sucesso("Comanda " + numero + ": " + produto.nome() + " lançado. Total "
                            + Formatos.dinheiro(lancada.total()) + ".");
                },
                this::falhou);
    }

    // ---- apoio ----

    /** Conflito de versão (outra máquina mexeu na comanda): repete com a mesma chave, sem o operador perceber. */
    private <T> T comRetentativa(Supplier<T> chamada) throws InterruptedException {
        for (int tentativa = 1; ; tentativa++) {
            try {
                return resiliente.executar(chamada);
            } catch (ErroApiException e) {
                if (!CONFLITOS.contains(e.codigo()) || tentativa >= TENTATIVAS_EM_CONFLITO) {
                    throw e;
                }
            }
        }
    }

    private static ItemComanda ultimaPesagem(Comanda comanda, int gramas) {
        return comanda.itens().stream()
                .filter(i ->
                        i.tipo() == TipoItem.PESADO && Integer.valueOf(gramas).equals(i.pesoGramas()))
                .max(Comparator.comparing(ItemComanda::lancadoEm))
                .orElseThrow();
    }

    private void registrar(int numero, String descricao, java.math.BigDecimal valor) {
        ultimos.addFirst(new Lancamento(numero, descricao, Formatos.dinheiro(valor), Instant.now()));
        if (ultimos.size() > MAXIMO_ULTIMOS) {
            ultimos.remove(MAXIMO_ULTIMOS, ultimos.size());
        }
    }

    private void falhou(Throwable erro) {
        erros.tratar(erro).ifPresent(this::erro);
    }

    public void avisar(String texto) {
        informar(texto);
    }

    private void informar(String texto) {
        mensagem.set(texto);
        mensagemDeErro.set(false);
    }

    private void sucesso(String texto) {
        informar(texto);
        sinal.sucesso();
    }

    private void erro(String texto) {
        mensagem.set(texto);
        mensagemDeErro.set(true);
        sinal.erro();
    }

    // ---- propriedades ----

    public StringProperty numeroDigitadoProperty() {
        return numeroDigitado;
    }

    public ObjectProperty<Integer> numeroAtualProperty() {
        return numeroAtual;
    }

    public ObjectProperty<Comanda> comandaProperty() {
        return comanda;
    }

    public StringProperty pesoExibidoProperty() {
        return pesoExibido;
    }

    public StringProperty situacaoPesoProperty() {
        return situacaoPeso;
    }

    public BooleanProperty balancaDisponivelProperty() {
        return balancaDisponivel;
    }

    public StringProperty avisoBalancaProperty() {
        return avisoBalanca;
    }

    public ObservableList<Produto> produtosPorQuilo() {
        return produtosPorQuilo;
    }

    public ObjectProperty<Produto> produtoPorQuiloProperty() {
        return produtoPorQuilo;
    }

    public ObservableList<Produto> produtosUnitarios() {
        return produtosUnitarios;
    }

    public ObservableList<Lancamento> ultimos() {
        return ultimos;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    public BooleanProperty mensagemDeErroProperty() {
        return mensagemDeErro;
    }

    public BooleanProperty ocupadoProperty() {
        return ocupado;
    }

    public BooleanProperty lancamentoAutomaticoProperty() {
        return lancamentoAutomatico;
    }

    public ObjectProperty<Integer> pesagemPendenteProperty() {
        return pesagemPendente;
    }
}
