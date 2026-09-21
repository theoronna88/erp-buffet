package com.suxberger.erp.servidor.vendas.dominio;

import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal;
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
import java.util.Optional;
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
    private UUID sessaoCaixaFechamentoId;

    /** Quantas vezes a comanda foi fechada (reabrir e fechar de novo gera um novo fechamento). */
    @Column(nullable = false)
    private int fechamentos;

    @Column(nullable = false)
    private Dinheiro desconto = Dinheiro.ZERO;

    private String documentoConsumidor;

    @Enumerated(EnumType.STRING)
    private TipoDocumentoFiscal tipoDocumentoFiscalSolicitado;

    private Instant canceladaEm;
    private UUID canceladaPorOperadorId;
    private UUID cancelamentoAutorizadoPor;
    private String motivoCancelamento;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "comanda_id", nullable = false)
    @OrderBy("registradoEm")
    private List<Pagamento> pagamentos = new ArrayList<>();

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

    // ---- caixa (invariantes 4 a 7) ----

    /**
     * Registra um pagamento. Em dinheiro, {@code valorInformado} é o que o cliente entregou: abate até o restante e o
     * excedente vira troco. Nas outras formas, não pode passar do restante.
     *
     * @param sessaoCaixa sessão de caixa em que o pagamento foi lançado (para o financeiro bloquear o fechamento do
     *     caixa se a comanda continuar aberta)
     */
    public Pagamento registrarPagamento(
            FormaPagamento forma, Dinheiro valorInformado, Autor autor, UUID sessaoCaixa, Instant quando) {
        exigirAberta();
        if (!valorInformado.positivo()) {
            throw new ErroNegocioException(CodigoErro.PAGAMENTO_INVALIDO, "Informe um valor maior que zero.");
        }
        Dinheiro restante = restante();
        if (!restante.positivo()) {
            throw new ErroNegocioException(CodigoErro.PAGAMENTO_INVALIDO, "A comanda já está paga.");
        }
        Pagamento pagamento;
        if (forma == FormaPagamento.DINHEIRO) {
            Dinheiro aplicado = valorInformado.maiorQue(restante) ? restante : valorInformado;
            pagamento = new Pagamento(forma, aplicado, valorInformado, sessaoCaixa, autor.operadorId(), quando);
        } else {
            if (valorInformado.maiorQue(restante)) {
                throw new ErroNegocioException(
                        CodigoErro.PAGAMENTO_INVALIDO,
                        "Valor maior que o restante (" + restante + "). Troco só existe em dinheiro.");
            }
            pagamento = new Pagamento(forma, valorInformado, null, sessaoCaixa, autor.operadorId(), quando);
        }
        pagamentos.add(pagamento);
        return pagamento;
    }

    public void removerPagamento(UUID pagamentoId) {
        exigirAberta();
        if (!pagamentos.removeIf(p -> p.getId().equals(pagamentoId))) {
            throw new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Pagamento não encontrado.");
        }
    }

    /** Invariante 6: o desconto não passa do subtotal (a autorização é exigida no endpoint e auditada). */
    public void aplicarDesconto(Dinheiro valor) {
        exigirAberta();
        if (valor.negativo() || valor.maiorQue(subtotal())) {
            throw new ErroNegocioException(
                    CodigoErro.DESCONTO_INVALIDO,
                    "O desconto precisa estar entre zero e o subtotal (" + subtotal() + ").");
        }
        Dinheiro anterior = desconto;
        desconto = valor;
        if (totalPago().maiorQue(total())) {
            desconto = anterior;
            throw new ErroNegocioException(
                    CodigoErro.DESCONTO_INVALIDO, "Remova pagamentos antes: o total ficaria menor que o já pago.");
        }
    }

    /** Invariante 7: exige motivo; o item cancelado sai do total, mas permanece no registro. */
    public ItemComanda cancelarItem(
            UUID itemId, String motivo, Autor autor, Optional<UUID> autorizador, Instant quando) {
        exigirAberta();
        if (motivo == null || motivo.isBlank()) {
            throw new ErroNegocioException(CodigoErro.REQUISICAO_INVALIDA, "Informe o motivo do cancelamento.");
        }
        ItemComanda item = itens.stream()
                .filter(i -> i.getId().equals(itemId) && !i.isCancelado())
                .findFirst()
                .orElseThrow(() -> new ErroNegocioException(
                        CodigoErro.RECURSO_NAO_ENCONTRADO, "Item não encontrado ou já cancelado."));
        if (totalPago().maiorQue(total().menos(item.getValorTotal()))) {
            throw new ErroNegocioException(
                    CodigoErro.DESCONTO_INVALIDO,
                    "Remova pagamentos ou o desconto antes: o total ficaria menor que o já pago.");
        }
        item.cancelar(motivo.strip(), autor.operadorId(), autorizador, quando);
        return item;
    }

    /** Invariante 4: ao menos um item não cancelado e a conta paga. */
    public void fechar(
            Autor autor,
            Optional<DocumentoConsumidor> documento,
            Optional<TipoDocumentoFiscal> tipoDocumento,
            UUID sessaoCaixa,
            Instant quando) {
        exigirAberta();
        if (itens.stream().allMatch(ItemComanda::isCancelado)) {
            throw new ErroNegocioException(CodigoErro.COMANDA_SEM_ITENS, "A comanda não tem itens.");
        }
        if (restante().positivo()) {
            throw new ErroNegocioException(CodigoErro.PAGAMENTO_INSUFICIENTE, "Falta pagar " + restante() + ".");
        }
        documentoConsumidor = documento.map(DocumentoConsumidor::digitos).orElse(null);
        tipoDocumentoFiscalSolicitado = tipoDocumento.orElse(null);
        status = StatusComanda.FECHADA;
        fechadaEm = quando;
        fechadaPorOperadorId = autor.operadorId();
        terminalFechamentoId = autor.terminalId();
        sessaoCaixaFechamentoId = sessaoCaixa;
        fechamentos++;
    }

    /**
     * Invariante 8: reabre a comanda fechada (com autorização, no endpoint), só na mesma sessão de caixa em que ela
     * fechou. Itens e pagamentos continuam; o caixa estorna os recebimentos e o fiscal cancela o documento deste
     * fechamento. <b>Regra a rever na Fase 7, com documento fiscal emitido.</b>
     *
     * @return o número do fechamento desfeito
     */
    public int reabrir(String motivo, UUID sessaoCaixaAberta) {
        if (status != StatusComanda.FECHADA) {
            throw new ErroNegocioException(
                    CodigoErro.COMANDA_NAO_FECHADA, "A comanda " + numero + " não está fechada.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new ErroNegocioException(CodigoErro.REQUISICAO_INVALIDA, "Informe o motivo da reabertura.");
        }
        if (!sessaoCaixaAberta.equals(sessaoCaixaFechamentoId)) {
            throw new ErroNegocioException(
                    CodigoErro.REABERTURA_FORA_DA_SESSAO,
                    "A comanda " + numero + " só pode ser reaberta no caixa e na sessão em que foi fechada.");
        }
        status = StatusComanda.ABERTA;
        fechadaEm = null;
        fechadaPorOperadorId = null;
        terminalFechamentoId = null;
        sessaoCaixaFechamentoId = null;
        return fechamentos;
    }

    /** Cancela a comanda aberta (com autorização, no endpoint). O número volta a ficar livre. */
    public void cancelar(String motivo, Autor autor, Optional<UUID> autorizador, Instant quando) {
        exigirAberta();
        if (motivo == null || motivo.isBlank()) {
            throw new ErroNegocioException(CodigoErro.REQUISICAO_INVALIDA, "Informe o motivo do cancelamento.");
        }
        status = StatusComanda.CANCELADA;
        canceladaEm = quando;
        canceladaPorOperadorId = autor.operadorId();
        cancelamentoAutorizadoPor = autorizador.orElse(null);
        motivoCancelamento = motivo.strip();
    }

    public Dinheiro totalPago() {
        return pagamentos.stream().map(Pagamento::getValor).reduce(Dinheiro.ZERO, Dinheiro::mais);
    }

    /** Quanto falta pagar (zero se já pago). */
    public Dinheiro restante() {
        Dinheiro falta = total().menos(totalPago());
        return falta.negativo() ? Dinheiro.ZERO : falta;
    }

    /** Troco total, só de pagamentos em dinheiro. */
    public Dinheiro troco() {
        return pagamentos.stream().map(Pagamento::troco).reduce(Dinheiro.ZERO, Dinheiro::mais);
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

    public List<Pagamento> getPagamentos() {
        return Collections.unmodifiableList(pagamentos);
    }

    public Optional<Instant> getFechadaEm() {
        return Optional.ofNullable(fechadaEm);
    }

    public Optional<UUID> getFechadaPorOperadorId() {
        return Optional.ofNullable(fechadaPorOperadorId);
    }

    public int getFechamentos() {
        return fechamentos;
    }

    public Optional<UUID> getSessaoCaixaFechamentoId() {
        return Optional.ofNullable(sessaoCaixaFechamentoId);
    }

    public Optional<UUID> getTerminalFechamentoId() {
        return Optional.ofNullable(terminalFechamentoId);
    }

    public Optional<String> getDocumentoConsumidor() {
        return Optional.ofNullable(documentoConsumidor);
    }

    public Optional<TipoDocumentoFiscal> getTipoDocumentoFiscalSolicitado() {
        return Optional.ofNullable(tipoDocumentoFiscalSolicitado);
    }

    public Optional<String> getMotivoCancelamento() {
        return Optional.ofNullable(motivoCancelamento);
    }
}
