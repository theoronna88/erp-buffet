package com.suxberger.erp.terminal.telas.caixa;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.DecisaoFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.contrato.financeiro.StatusSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ValorPorForma;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ComandaResumo;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.ItemComanda;
import com.suxberger.erp.contrato.vendas.Pagamento;
import com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal;
import com.suxberger.erp.terminal.api.ErroApiException;
import com.suxberger.erp.terminal.conexao.ExecucaoResiliente;
import com.suxberger.erp.terminal.sessao.SessaoOperador;
import com.suxberger.erp.terminal.ui.Formatos;
import com.suxberger.erp.terminal.ui.Sinalizador;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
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
 * Caixa (seção 11.4 do plano): sessão de caixa, leitura da comanda, itens de última hora, pagamentos múltiplos com
 * troco, CPF na nota e fechamento (comprovante + gaveta), comandas abertas ao vivo, sangria, suprimento e fechamento
 * do caixa. Ações restritas pedem o PIN de um gerente quando o operador não tem a permissão.
 */
public class CaixaViewModel {

    static final int TENTATIVAS_EM_CONFLITO = 3;
    private static final Set<String> CONFLITOS =
            Set.of(CodigoErro.COMANDA_ALTERADA.name(), CodigoErro.REGISTRO_ALTERADO.name());

    private final ServicoDeCaixa servico;
    private final Tarefas tarefas;
    private final ExecucaoResiliente resiliente;
    private final TratamentoDeErros erros;
    private final Sinalizador sinal;
    private final Supplier<UUID> novaChave;
    private final SessaoOperador sessao;
    private final SaidaDoCaixa saida;
    private final PedidoDeAutorizacao autorizacao;

    private final ObjectProperty<SessaoCaixa> sessaoCaixa = new SimpleObjectProperty<>();
    private final BooleanProperty carregado = new SimpleBooleanProperty();
    private final ObservableList<ComandaResumo> abertas = FXCollections.observableArrayList();
    private final ObservableList<Produto> produtosUnitarios = FXCollections.observableArrayList();
    private final StringProperty numeroDigitado = new SimpleStringProperty("");
    private final ObjectProperty<Comanda> comanda = new SimpleObjectProperty<>();
    private final StringProperty valorPagamento = new SimpleStringProperty("");
    private final StringProperty documento = new SimpleStringProperty("");
    private final BooleanProperty notaGrande = new SimpleBooleanProperty();
    private final StringProperty mensagem = new SimpleStringProperty("");
    private final BooleanProperty mensagemDeErro = new SimpleBooleanProperty();
    private final BooleanProperty ocupado = new SimpleBooleanProperty();
    private final ObjectProperty<ConferenciaCaixa> divergencia = new SimpleObjectProperty<>();
    /** Sessão cuja decisão está sendo enviada deste terminal (o aviso do servidor não imprime de novo). */
    private UUID decidindoAqui;

    private List<ValorPorForma> contagemPendente;

    public CaixaViewModel(
            ServicoDeCaixa servico,
            Tarefas tarefas,
            ExecucaoResiliente resiliente,
            TratamentoDeErros erros,
            Sinalizador sinal,
            Supplier<UUID> novaChave,
            SessaoOperador sessao,
            SaidaDoCaixa saida,
            PedidoDeAutorizacao autorizacao) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.resiliente = resiliente;
        this.erros = erros;
        this.sinal = sinal;
        this.novaChave = novaChave;
        this.sessao = sessao;
        this.saida = saida;
        this.autorizacao = autorizacao;
        comanda.addListener((obs, antes, agora) -> {
            valorPagamento.set(agora == null ? "" : Formatos.valorEditavel(agora.restante()));
            if (agora == null || antes == null || !agora.id().equals(antes.id())) {
                documento.set("");
                notaGrande.set(false);
            }
        });
    }

    // ---- carga ----

    public void carregar() {
        tarefas.executar(
                () -> new Carga(servico.sessaoAtual(), servico.abertas(), servico.produtosAtivos()),
                carga -> {
                    sessaoCaixa.set(carga.sessao().orElse(null));
                    abertas.setAll(carga.abertas());
                    produtosUnitarios.setAll(carga.produtos().stream()
                            .filter(p -> p.tipo() == TipoProduto.UNITARIO)
                            .sorted(Comparator.comparing(Produto::nome))
                            .toList());
                    carregado.set(true);
                    recarregarComanda();
                },
                this::falhou);
    }

    /** Outra máquina mudou (ou fechou) uma comanda: atualiza a lista e, se for a da tela, a própria comanda. */
    public void comandaMudou(UUID comandaId) {
        tarefas.executar(servico::abertas, (List<ComandaResumo> lista) -> abertas.setAll(lista), this::falhou);
        Comanda atual = comanda.get();
        if (atual != null && atual.id().equals(comandaId)) {
            recarregarComanda();
        }
    }

    public void carregarProdutos() {
        tarefas.executar(
                servico::produtosAtivos,
                produtos -> produtosUnitarios.setAll(produtos.stream()
                        .filter(p -> p.tipo() == TipoProduto.UNITARIO)
                        .sorted(Comparator.comparing(Produto::nome))
                        .toList()),
                this::falhou);
    }

    // ---- sessão de caixa ----

    /**
     * Texto da confirmação de abertura, ou vazio (com mensagem de erro) se o fundo não foi informado corretamente.
     */
    public Optional<String> confirmacaoDeAbertura(String fundo) {
        if (fundo == null || fundo.isBlank()) {
            erro("Conte o dinheiro da gaveta e informe o fundo de troco.");
            return Optional.empty();
        }
        return valor(fundo)
                .map(v -> "Confirma a abertura do caixa com fundo de troco de " + Formatos.dinheiro(v) + "?");
    }

    /** Abre o caixa com o fundo de troco já confirmado pelo operador. */
    public void abrirCaixa(String fundo) {
        if (fundo == null || fundo.isBlank()) {
            erro("Conte o dinheiro da gaveta e informe o fundo de troco.");
            return;
        }
        valor(fundo)
                .ifPresent(valor -> tarefas.executar(
                        () -> servico.abrirCaixa(valor),
                        aberta -> {
                            sessaoCaixa.set(aberta);
                            sucesso("Caixa aberto com fundo de " + Formatos.dinheiro(valor) + ".");
                        },
                        this::falhou));
    }

    public void sangria(String valorTexto, String motivo) {
        SessaoCaixa atual = sessaoCaixa.get();
        Optional<BigDecimal> valor = valor(valorTexto);
        if (atual == null || valor.isEmpty()) {
            return;
        }
        Optional<Optional<String>> autorizador = autorizar(Permissao.SANGRIA, "Sangria");
        if (autorizador.isEmpty()) {
            return;
        }
        UUID chave = novaChave.get();
        tarefas.executar(
                () -> resiliente.executar(
                        () -> servico.sangria(atual.id(), valor.get(), motivo, autorizador.get(), chave)),
                nova -> {
                    sessaoCaixa.set(nova);
                    sucesso("Sangria de " + Formatos.dinheiro(valor.get()) + " registrada.");
                    gaveta();
                },
                this::falhou);
    }

    public void suprimento(String valorTexto, String motivo) {
        SessaoCaixa atual = sessaoCaixa.get();
        Optional<BigDecimal> valor = valor(valorTexto);
        if (atual == null || valor.isEmpty()) {
            return;
        }
        UUID chave = novaChave.get();
        tarefas.executar(
                () -> resiliente.executar(() -> servico.suprimento(atual.id(), valor.get(), motivo, chave)),
                nova -> {
                    sessaoCaixa.set(nova);
                    sucesso("Suprimento de " + Formatos.dinheiro(valor.get()) + " registrado.");
                    gaveta();
                },
                this::falhou);
    }

    /**
     * Fechamento do caixa, passo 1: confere a contagem sem fechar. Se bater em todas as formas, fecha e imprime o
     * relatório. Se não bater, mostra a divergência ({@link #divergenciaProperty()}) e pede a justificativa.
     */
    public void fecharCaixa(Map<FormaPagamento, String> contagem) {
        SessaoCaixa atual = sessaoCaixa.get();
        Optional<List<ValorPorForma>> contado = contado(contagem);
        if (atual == null || contado.isEmpty()) {
            return;
        }
        tarefas.executar(
                () -> servico.conferirCaixa(atual.id(), contado.get()),
                conferencia -> {
                    if (conferencia.divergente()) {
                        contagemPendente = contado.get();
                        erro("O caixa não bateu em " + formasDivergentes(conferencia) + ". Explique o que aconteceu.");
                        divergencia.set(conferencia);
                    } else {
                        concluirFechamento(atual, contado.get(), Optional.empty());
                    }
                },
                this::falhou);
    }

    /** Passo 2, quando não bateu: fecha com a justificativa; o caixa passa a aguardar a aprovação do gerente. */
    public void fecharComJustificativa(String justificativa) {
        SessaoCaixa atual = sessaoCaixa.get();
        if (atual == null || contagemPendente == null) {
            return;
        }
        if (justificativa == null || justificativa.isBlank()) {
            erro("Escreva o que aconteceu: a justificativa é obrigatória quando o caixa não bate.");
            return;
        }
        divergencia.set(null);
        concluirFechamento(atual, contagemPendente, Optional.of(justificativa.strip()));
    }

    /** O operador desistiu de fechar (vai recontar). */
    public void cancelarFechamento() {
        divergencia.set(null);
        contagemPendente = null;
    }

    /**
     * Decisão do gerente sobre o caixa que não bateu: aprovar com justificativa, ou corrigir a contagem com parecer.
     * Pede o PIN do gerente se o operador logado não puder aprovar.
     */
    public void decidirFechamento(
            DecisaoFechamentoCaixa decisao, String parecer, Map<FormaPagamento, String> contagemCorrigida) {
        SessaoCaixa atual = sessaoCaixa.get();
        if (atual == null || atual.status() != StatusSessaoCaixa.AGUARDANDO_APROVACAO) {
            return;
        }
        if (parecer == null || parecer.isBlank()) {
            erro(
                    decisao == DecisaoFechamentoCaixa.APROVADO
                            ? "Escreva a justificativa da aprovação."
                            : "Escreva o parecer do que foi feito.");
            return;
        }
        List<ValorPorForma> corrigido = List.of();
        if (decisao == DecisaoFechamentoCaixa.CORRIGIDO) {
            Optional<List<ValorPorForma>> contado = contado(contagemCorrigida);
            if (contado.isEmpty()) {
                return;
            }
            corrigido = contado.get();
        }
        Optional<Optional<String>> autorizador =
                autorizar(Permissao.APROVAR_FECHAMENTO_CAIXA, "Aprovar o fechamento do caixa");
        if (autorizador.isEmpty()) {
            return;
        }
        List<ValorPorForma> contadoCorrigido = corrigido;
        String operador = nomeDoOperador();
        decidindoAqui = atual.id();
        tarefas.executar(
                () -> {
                    ConferenciaCaixa decidida = servico.aprovarFechamento(
                            atual.id(), decisao, parecer.strip(), contadoCorrigido, autorizador.get());
                    imprimirSemFalhar(() -> saida.relatorioDeCaixa(decidida, operador));
                    return decidida;
                },
                decidida -> {
                    sessaoCaixa.set(null);
                    sucesso(
                            decisao == DecisaoFechamentoCaixa.APROVADO
                                    ? "Fechamento aprovado pelo gerente. Caixa fechado."
                                    : "Fechamento corrigido pelo gerente. Caixa fechado.");
                },
                this::falhou);
    }

    /**
     * O gerente decidiu o fechamento deste caixa em outro terminal: imprime o relatório aqui, na impressora do caixa,
     * e libera a tela.
     */
    public void fechamentoDecidido(UUID sessaoId, DecisaoFechamentoCaixa decisao) {
        SessaoCaixa atual = sessaoCaixa.get();
        if (atual == null
                || !atual.id().equals(sessaoId)
                || atual.status() != StatusSessaoCaixa.AGUARDANDO_APROVACAO
                || sessaoId.equals(decidindoAqui)) {
            return;
        }
        String operador = nomeDoOperador();
        tarefas.executar(
                () -> {
                    ConferenciaCaixa conferencia = servico.conferencia(sessaoId);
                    imprimirSemFalhar(() -> saida.relatorioDeCaixa(conferencia, operador));
                    return conferencia;
                },
                conferencia -> {
                    sessaoCaixa.set(null);
                    sucesso(
                            decisao == DecisaoFechamentoCaixa.APROVADO
                                    ? "Fechamento aprovado pelo gerente. Caixa fechado."
                                    : "Fechamento corrigido pelo gerente. Caixa fechado.");
                },
                this::falhou);
    }

    private void concluirFechamento(SessaoCaixa atual, List<ValorPorForma> contado, Optional<String> justificativa) {
        UUID chave = novaChave.get();
        String operador = nomeDoOperador();
        tarefas.executar(
                () -> {
                    ConferenciaCaixa conferencia =
                            resiliente.executar(() -> servico.fecharCaixa(atual.id(), contado, justificativa, chave));
                    if (conferencia.status() == StatusSessaoCaixa.FECHADA) {
                        imprimirSemFalhar(() -> saida.relatorioDeCaixa(conferencia, operador));
                    }
                    return conferencia;
                },
                conferencia -> {
                    contagemPendente = null;
                    comanda.set(null);
                    if (conferencia.status() == StatusSessaoCaixa.FECHADA) {
                        sessaoCaixa.set(null);
                        sucesso("Caixa fechado. Todas as formas de pagamento bateram.");
                    } else {
                        erro("Fechamento registrado com a justificativa. Aguardando a aprovação de um gerente.");
                        tarefas.executar(servico::sessaoAtual, s -> sessaoCaixa.set(s.orElse(null)), this::falhou);
                    }
                },
                this::falhou);
    }

    private Optional<List<ValorPorForma>> contado(Map<FormaPagamento, String> contagem) {
        List<ValorPorForma> contado = new ArrayList<>();
        for (Map.Entry<FormaPagamento, String> entrada : contagem.entrySet()) {
            if (entrada.getValue() == null || entrada.getValue().isBlank()) {
                continue;
            }
            Optional<BigDecimal> valor = valor(entrada.getValue());
            if (valor.isEmpty()) {
                return Optional.empty();
            }
            contado.add(new ValorPorForma(entrada.getKey(), valor.get()));
        }
        return Optional.of(contado);
    }

    private static String formasDivergentes(ConferenciaCaixa conferencia) {
        return String.join(
                ", ",
                conferencia.linhas().stream()
                        .filter(l -> !l.bate())
                        .map(l -> com.suxberger.erp.terminal.impressao.Layouts.nomeDaForma(l.forma()))
                        .toList());
    }

    // ---- comanda ----

    public void lerComanda() {
        if (!caixaAberto()) {
            numeroDigitado.set("");
            return;
        }
        String texto = numeroDigitado.get() == null ? "" : numeroDigitado.get().strip();
        numeroDigitado.set("");
        int numero;
        try {
            numero = Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            erro("Número de comanda inválido: \"" + texto + "\".");
            return;
        }
        abrirComanda(numero);
    }

    public void selecionar(ComandaResumo resumo) {
        if (!caixaAberto()) {
            return;
        }
        abrirComanda(resumo.numero());
    }

    private void abrirComanda(int numero) {
        tarefas.executar(
                () -> servico.abertaComNumero(numero),
                encontrada -> {
                    comanda.set(encontrada.orElse(null));
                    if (encontrada.isEmpty()) {
                        erro("A comanda " + numero + " não está aberta.");
                    } else {
                        informar("Comanda " + numero + ": "
                                + Formatos.dinheiro(encontrada.get().total()) + ".");
                    }
                },
                this::falhou);
    }

    public void limparComanda() {
        comanda.set(null);
    }

    private void recarregarComanda() {
        Comanda atual = comanda.get();
        if (atual == null) {
            return;
        }
        tarefas.executar(
                () -> servico.abertaComNumero(atual.numero()),
                encontrada -> {
                    if (encontrada.isPresent() && encontrada.get().id().equals(atual.id())) {
                        comanda.set(encontrada.get());
                    } else if (comanda.get() != null && comanda.get().id().equals(atual.id())) {
                        comanda.set(null);
                        informar("A comanda " + atual.numero() + " foi fechada ou cancelada em outro terminal.");
                    }
                },
                this::falhou);
    }

    public void lancarItem(Produto produto) {
        Comanda atual = exigirComanda();
        if (atual == null) {
            return;
        }
        UUID chave = novaChave.get();
        alterar(c -> servico.lancarItem(c.numero(), produto.id(), 1, chave), produto.nome() + " lançado.");
    }

    public void pagar(FormaPagamento forma) {
        Comanda atual = exigirComanda();
        if (atual == null) {
            return;
        }
        Optional<BigDecimal> valor = valor(valorPagamento.get());
        if (valor.isEmpty()) {
            return;
        }
        UUID chave = novaChave.get();
        alterar(
                c -> servico.pagar(c.id(), forma, valor.get(), chave),
                com.suxberger.erp.terminal.impressao.Layouts.nomeDaForma(forma) + ": " + Formatos.dinheiro(valor.get())
                        + ".");
    }

    public void removerPagamento(Pagamento pagamento) {
        alterar(c -> servico.removerPagamento(c.id(), pagamento.id()), "Pagamento removido.");
    }

    public void aplicarDesconto(String valorTexto, String motivo) {
        if (exigirComanda() == null) {
            return;
        }
        Optional<BigDecimal> valor = valor(valorTexto);
        if (valor.isEmpty()) {
            return;
        }
        autorizar(Permissao.DAR_DESCONTO, "Desconto")
                .ifPresent(autorizador -> alterar(
                        c -> servico.desconto(c.id(), valor.get(), motivo, autorizador),
                        "Desconto de " + Formatos.dinheiro(valor.get()) + " aplicado."));
    }

    public void cancelarItem(ItemComanda item, String motivo) {
        if (exigirComanda() == null) {
            return;
        }
        autorizar(Permissao.CANCELAR_ITEM, "Cancelar item")
                .ifPresent(autorizador -> alterar(
                        c -> servico.cancelarItem(c.id(), item.id(), motivo, autorizador),
                        item.descricao() + " cancelado."));
    }

    public void cancelarComanda(String motivo) {
        Comanda atual = exigirComanda();
        if (atual == null) {
            return;
        }
        autorizar(Permissao.CANCELAR_COMANDA, "Cancelar comanda")
                .ifPresent(autorizador -> tarefas.executar(
                        () -> servico.cancelarComanda(atual.id(), motivo, autorizador),
                        cancelada -> {
                            comanda.set(null);
                            sucesso("Comanda " + cancelada.numero() + " cancelada.");
                            tarefas.executar(
                                    servico::abertas,
                                    (List<ComandaResumo> lista) -> abertas.setAll(lista),
                                    this::falhou);
                        },
                        this::falhou));
    }

    /** Comandas fechadas nesta sessão de caixa, para escolher qual reabrir. */
    public void buscarFechadas(java.util.function.Consumer<List<ComandaResumo>> quandoChegar) {
        if (!caixaAberto()) {
            return;
        }
        tarefas.executar(
                servico::fechadasNestaSessao,
                lista -> {
                    if (lista.isEmpty()) {
                        informar("Nenhuma comanda fechada nesta sessão de caixa.");
                    } else {
                        quandoChegar.accept(lista);
                    }
                },
                this::falhou);
    }

    /**
     * Reabre a comanda fechada nesta sessão (invariante 8), com o PIN de um gerente se o operador não tiver a
     * permissão. O caixa estorna o recebimento; a comanda volta para a tela para ser corrigida e fechada de novo.
     */
    public void reabrir(ComandaResumo fechada, String motivo) {
        if (!caixaAberto()) {
            return;
        }
        if (motivo == null || motivo.isBlank()) {
            erro("Informe o motivo da reabertura.");
            return;
        }
        UUID chave = novaChave.get();
        autorizar(Permissao.REABRIR_COMANDA, "Reabrir a comanda " + fechada.numero())
                .ifPresent(autorizador -> tarefas.executar(
                        () -> resiliente.executar(
                                () -> servico.reabrir(fechada.id(), motivo.strip(), autorizador, chave)),
                        reaberta -> {
                            comanda.set(reaberta);
                            sucesso("Comanda " + reaberta.numero()
                                    + " reaberta. O recebimento foi estornado; corrija e feche de novo.");
                            tarefas.executar(
                                    servico::abertas,
                                    (List<ComandaResumo> lista) -> abertas.setAll(lista),
                                    this::falhou);
                        },
                        this::falhou));
    }

    public void imprimirConferencia() {
        Comanda atual = exigirComanda();
        if (atual == null) {
            return;
        }
        tarefas.executar(
                () -> saida.conferencia(atual),
                impresso ->
                        informar(impresso ? "Conferência impressa." : "Nenhuma impressora de comprovante configurada."),
                this::falhou);
    }

    /** Fecha a comanda paga: comprovante e, se houve dinheiro, gaveta. Exige o caixa aberto. */
    public void fechar() {
        Comanda atual = exigirComanda();
        if (atual == null || ocupado.get()) {
            return;
        }
        if (atual.restante().signum() > 0) {
            erro("Falta pagar " + Formatos.dinheiro(atual.restante()) + ".");
            return;
        }
        Optional<String> cpf =
                Optional.ofNullable(documento.get()).map(String::strip).filter(d -> !d.isEmpty());
        TipoDocumentoFiscal tipo = notaGrande.get() ? TipoDocumentoFiscal.NOTA_GRANDE : TipoDocumentoFiscal.CUPOM;
        UUID chave = novaChave.get();
        String operador = nomeDoOperador();
        boolean dinheiro = atual.pagamentos().stream().anyMatch(p -> p.forma() == FormaPagamento.DINHEIRO);
        ocupado.set(true);
        tarefas.executar(
                () -> {
                    Comanda fechada = comRetentativa(() -> servico.fechar(atual.id(), cpf, tipo, chave));
                    List<String> avisos = new ArrayList<>();
                    imprimirSemFalhar(() -> saida.comprovante(fechada, operador))
                            .ifPresent(avisos::add);
                    if (dinheiro) {
                        imprimirSemFalhar(saida::abrirGaveta).ifPresent(avisos::add);
                    }
                    return new Fechamento(fechada, avisos);
                },
                fechamento -> {
                    ocupado.set(false);
                    comanda.set(null);
                    Comanda fechada = fechamento.comanda();
                    String texto = "Comanda " + fechada.numero() + " fechada."
                            + (fechada.troco().signum() > 0
                                    ? " Troco: " + Formatos.dinheiro(fechada.troco()) + "."
                                    : "");
                    if (fechamento.avisos().isEmpty()) {
                        sucesso(texto);
                    } else {
                        erro(texto + " " + String.join(" ", fechamento.avisos()));
                    }
                    atualizarSessaoEAbertas();
                },
                erro -> {
                    ocupado.set(false);
                    falhou(erro);
                });
    }

    // ---- apoio ----

    private void alterar(Function<Comanda, Comanda> chamada, String sucesso) {
        Comanda atual = exigirComanda();
        if (atual == null) {
            return;
        }
        tarefas.executar(
                () -> comRetentativa(() -> chamada.apply(atual)),
                alterada -> {
                    comanda.set(alterada);
                    sucesso(sucesso);
                },
                this::falhou);
    }

    private void atualizarSessaoEAbertas() {
        tarefas.executar(
                () -> new Carga(servico.sessaoAtual(), servico.abertas(), List.of()),
                carga -> {
                    sessaoCaixa.set(carga.sessao().orElse(null));
                    abertas.setAll(carga.abertas());
                },
                this::falhou);
    }

    /** Autorização vazia: o operador tem a permissão. Resultado vazio: o gerente cancelou o diálogo. */
    private Optional<Optional<String>> autorizar(Permissao permissao, String acao) {
        if (sessao.tem(permissao)) {
            return Optional.of(Optional.empty());
        }
        return autorizacao.pedirPin(acao).map(Optional::of);
    }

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

    /** Falha de impressão não desfaz a venda: vira aviso. */
    private static Optional<String> imprimirSemFalhar(Supplier<Boolean> impressao) {
        try {
            impressao.get();
            return Optional.empty();
        } catch (RuntimeException e) {
            return Optional.of("Falha na impressora: " + e.getMessage());
        }
    }

    private void gaveta() {
        tarefas.executar(
                saida::abrirGaveta, aberta -> {}, erro -> erro("Falha ao abrir a gaveta: " + erro.getMessage()));
    }

    /** Nenhuma operação de caixa antes de abrir o caixa com o fundo de troco. */
    private boolean caixaAberto() {
        SessaoCaixa atual = sessaoCaixa.get();
        if (atual != null && atual.status() == StatusSessaoCaixa.AGUARDANDO_APROVACAO) {
            erro("O fechamento deste caixa aguarda a aprovação de um gerente.");
            return false;
        }
        if (atual == null) {
            erro("Abra o caixa e confirme o fundo de troco antes de operar.");
            return false;
        }
        return true;
    }

    private Comanda exigirComanda() {
        if (!caixaAberto()) {
            return null;
        }
        if (comanda.get() == null) {
            erro("Leia ou escolha uma comanda.");
        }
        return comanda.get();
    }

    private Optional<BigDecimal> valor(String texto) {
        try {
            BigDecimal valor = Formatos.lerValor(texto);
            if (valor.signum() < 0) {
                erro("O valor não pode ser negativo.");
                return Optional.empty();
            }
            return Optional.of(valor);
        } catch (IllegalArgumentException e) {
            erro(e.getMessage());
            return Optional.empty();
        }
    }

    private String nomeDoOperador() {
        return sessao.atual().map(s -> s.operador().nome()).orElse("");
    }

    private void falhou(Throwable erro) {
        erros.tratar(erro).ifPresent(this::erro);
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

    private record Carga(Optional<SessaoCaixa> sessao, List<ComandaResumo> abertas, List<Produto> produtos) {}

    private record Fechamento(Comanda comanda, List<String> avisos) {}

    // ---- propriedades ----

    public ObjectProperty<SessaoCaixa> sessaoCaixaProperty() {
        return sessaoCaixa;
    }

    public BooleanProperty carregadoProperty() {
        return carregado;
    }

    public ObservableList<ComandaResumo> abertas() {
        return abertas;
    }

    public ObservableList<Produto> produtosUnitarios() {
        return produtosUnitarios;
    }

    public StringProperty numeroDigitadoProperty() {
        return numeroDigitado;
    }

    public ObjectProperty<Comanda> comandaProperty() {
        return comanda;
    }

    public StringProperty valorPagamentoProperty() {
        return valorPagamento;
    }

    public StringProperty documentoProperty() {
        return documento;
    }

    public BooleanProperty notaGrandeProperty() {
        return notaGrande;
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

    /** Conferência que não bateu, esperando a justificativa do operador; {@code null} quando não há. */
    public ObjectProperty<ConferenciaCaixa> divergenciaProperty() {
        return divergencia;
    }
}
