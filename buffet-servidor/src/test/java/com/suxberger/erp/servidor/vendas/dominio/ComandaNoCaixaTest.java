package com.suxberger.erp.servidor.vendas.dominio;

import static com.suxberger.erp.servidor.vendas.dominio.ComandaTest.AGORA;
import static com.suxberger.erp.servidor.vendas.dominio.ComandaTest.AUTOR;
import static com.suxberger.erp.servidor.vendas.dominio.ComandaTest.BUFFET;
import static com.suxberger.erp.servidor.vendas.dominio.ComandaTest.MINIMO;
import static com.suxberger.erp.servidor.vendas.dominio.ComandaTest.SUCO;
import static com.suxberger.erp.servidor.vendas.dominio.ComandaTest.codigo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.contrato.vendas.StatusComanda;
import com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Invariantes 4 a 7 da comanda (pagamento, troco, desconto, cancelamento, fechamento), sem Spring. */
class ComandaNoCaixaTest {

    private static final UUID SESSAO = UUID.randomUUID();

    private Comanda comanda;
    private ItemComanda pesagem;

    /** Comanda de R$ 44,85: pesagem de 520 g (R$ 36,35) + suco (R$ 8,50). */
    @BeforeEach
    void preparar() {
        comanda = Comanda.abrir(10, AUTOR, AGORA);
        pesagem = comanda.lancarPesagem(BUFFET, new Peso(520), MINIMO, AUTOR, AGORA);
        comanda.lancarItem(SUCO, 1, AUTOR, AGORA);
    }

    @Test
    void pagamentoMistoComPixEDinheiroCalculaTrocoEFecha() {
        comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("20.00"), AUTOR, SESSAO, AGORA);
        Pagamento dinheiro =
                comanda.registrarPagamento(FormaPagamento.DINHEIRO, Dinheiro.de("50.00"), AUTOR, SESSAO, AGORA);

        assertThat(dinheiro.getValor()).isEqualTo(Dinheiro.de("24.85"));
        assertThat(dinheiro.getValorRecebido()).contains(Dinheiro.de("50.00"));
        assertThat(comanda.troco()).isEqualTo(Dinheiro.de("25.15"));
        assertThat(comanda.totalPago()).isEqualTo(Dinheiro.de("44.85"));
        assertThat(comanda.restante()).isEqualTo(Dinheiro.ZERO);

        comanda.fechar(AUTOR, Optional.empty(), Optional.empty(), SESSAO, AGORA);

        assertThat(comanda.getStatus()).isEqualTo(StatusComanda.FECHADA);
        assertThat(comanda.getTerminalFechamentoId()).contains(AUTOR.terminalId());
    }

    @Test
    void trocoSoExisteEmDinheiro() {
        assertThatThrownBy(() ->
                        comanda.registrarPagamento(FormaPagamento.CREDITO, Dinheiro.de("50.00"), AUTOR, SESSAO, AGORA))
                .satisfies(codigo(CodigoErro.PAGAMENTO_INVALIDO));
    }

    @Test
    void naoFechaSemPagarTudo() {
        comanda.registrarPagamento(FormaPagamento.DEBITO, Dinheiro.de("40.00"), AUTOR, SESSAO, AGORA);

        assertThatThrownBy(() -> comanda.fechar(AUTOR, Optional.empty(), Optional.empty(), SESSAO, AGORA))
                .satisfies(codigo(CodigoErro.PAGAMENTO_INSUFICIENTE));
    }

    @Test
    void naoFechaSemItens() {
        Comanda vazia = Comanda.abrir(11, AUTOR, AGORA);

        assertThatThrownBy(() -> vazia.fechar(AUTOR, Optional.empty(), Optional.empty(), SESSAO, AGORA))
                .satisfies(codigo(CodigoErro.COMANDA_SEM_ITENS));
    }

    @Test
    void comandaPagaNaoAceitaMaisPagamentos() {
        comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("44.85"), AUTOR, SESSAO, AGORA);

        assertThatThrownBy(
                        () -> comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("1.00"), AUTOR, SESSAO, AGORA))
                .satisfies(codigo(CodigoErro.PAGAMENTO_INVALIDO));
    }

    @Test
    void removerPagamentoVoltaOValorAoRestante() {
        Pagamento pix = comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("10.00"), AUTOR, SESSAO, AGORA);

        comanda.removerPagamento(pix.getId());

        assertThat(comanda.restante()).isEqualTo(Dinheiro.de("44.85"));
    }

    @Test
    void descontoNaoPassaDoSubtotalNemDoJaPago() {
        comanda.aplicarDesconto(Dinheiro.de("4.85"));
        assertThat(comanda.total()).isEqualTo(Dinheiro.de("40.00"));

        assertThatThrownBy(() -> comanda.aplicarDesconto(Dinheiro.de("44.86")))
                .satisfies(codigo(CodigoErro.DESCONTO_INVALIDO));

        comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("40.00"), AUTOR, SESSAO, AGORA);
        assertThatThrownBy(() -> comanda.aplicarDesconto(Dinheiro.de("10.00")))
                .satisfies(codigo(CodigoErro.DESCONTO_INVALIDO));
        assertThat(comanda.getDesconto()).isEqualTo(Dinheiro.de("4.85"));
    }

    @Test
    void itemCanceladoSaiDoTotalMasFicaNoRegistroComMotivoEAutorizador() {
        UUID gerente = UUID.randomUUID();

        comanda.cancelarItem(pesagem.getId(), "Prato pesado na comanda errada", AUTOR, Optional.of(gerente), AGORA);

        assertThat(comanda.total()).isEqualTo(Dinheiro.de("8.50"));
        assertThat(comanda.getItens()).hasSize(2);
        assertThat(pesagem.isCancelado()).isTrue();
        assertThat(pesagem.getMotivoCancelamento()).contains("Prato pesado na comanda errada");
        assertThat(pesagem.getAutorizadoPorOperadorId()).contains(gerente);
    }

    @Test
    void cancelamentoDeItemExigeMotivoENaoDeixaOTotalAbaixoDoPago() {
        assertThatThrownBy(() -> comanda.cancelarItem(pesagem.getId(), " ", AUTOR, Optional.empty(), AGORA))
                .satisfies(codigo(CodigoErro.REQUISICAO_INVALIDA));

        comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("40.00"), AUTOR, SESSAO, AGORA);
        assertThatThrownBy(() -> comanda.cancelarItem(pesagem.getId(), "erro", AUTOR, Optional.empty(), AGORA))
                .satisfies(codigo(CodigoErro.DESCONTO_INVALIDO));
        assertThat(pesagem.isCancelado()).as("nada mudou").isFalse();
    }

    @Test
    void comandaFechadaNaoAceitaNadaInvariante1() {
        comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("44.85"), AUTOR, SESSAO, AGORA);
        comanda.fechar(AUTOR, Optional.empty(), Optional.empty(), SESSAO, AGORA);

        assertThatThrownBy(() -> comanda.lancarItem(SUCO, 1, AUTOR, AGORA))
                .satisfies(codigo(CodigoErro.COMANDA_NAO_ABERTA));
        assertThatThrownBy(
                        () -> comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("1.00"), AUTOR, SESSAO, AGORA))
                .satisfies(codigo(CodigoErro.COMANDA_NAO_ABERTA));
    }

    @Test
    void cpfNaNotaENotaGrandeFicamGravados() {
        comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("44.85"), AUTOR, SESSAO, AGORA);

        comanda.fechar(
                AUTOR,
                Optional.of(new DocumentoConsumidor("529.982.247-25")),
                Optional.of(TipoDocumentoFiscal.NOTA_GRANDE),
                SESSAO,
                AGORA);

        assertThat(comanda.getDocumentoConsumidor()).contains("52998224725");
        assertThat(comanda.getTipoDocumentoFiscalSolicitado()).contains(TipoDocumentoFiscal.NOTA_GRANDE);
    }

    @Test
    void documentoDoConsumidorConfereDigitos() {
        assertThat(new DocumentoConsumidor("11.222.333/0001-81").digitos()).isEqualTo("11222333000181");
        assertThatThrownBy(() -> new DocumentoConsumidor("529.982.247-24"))
                .satisfies(codigo(CodigoErro.DOCUMENTO_CONSUMIDOR_INVALIDO));
        assertThatThrownBy(() -> new DocumentoConsumidor("111.111.111-11"))
                .satisfies(codigo(CodigoErro.DOCUMENTO_CONSUMIDOR_INVALIDO));
        assertThatThrownBy(() -> new DocumentoConsumidor("123"))
                .satisfies(codigo(CodigoErro.DOCUMENTO_CONSUMIDOR_INVALIDO));
    }

    @Test
    void cancelarComandaAbertaExigeMotivo() {
        assertThatThrownBy(() -> comanda.cancelar("", AUTOR, Optional.empty(), AGORA))
                .satisfies(codigo(CodigoErro.REQUISICAO_INVALIDA));

        comanda.cancelar("Cliente desistiu", AUTOR, Optional.of(UUID.randomUUID()), AGORA);

        assertThat(comanda.getStatus()).isEqualTo(StatusComanda.CANCELADA);
        assertThat(comanda.getMotivoCancelamento()).contains("Cliente desistiu");
    }

    // ---- invariante 8: reabertura ----

    @Test
    void reabreNaMesmaSessaoEFecharDeNovoEhOutroFechamento() {
        comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("44.85"), AUTOR, SESSAO, AGORA);
        comanda.fechar(AUTOR, Optional.empty(), Optional.empty(), SESSAO, AGORA);
        assertThat(comanda.getFechamentos()).isEqualTo(1);

        int desfeito = comanda.reabrir("Pagou no débito, não no Pix", SESSAO);

        assertThat(desfeito).isEqualTo(1);
        assertThat(comanda.getStatus()).isEqualTo(StatusComanda.ABERTA);
        assertThat(comanda.getFechadaEm()).isEmpty();
        assertThat(comanda.getPagamentos())
                .as("pagamentos continuam para corrigir")
                .hasSize(1);

        comanda.removerPagamento(comanda.getPagamentos().getFirst().getId());
        comanda.registrarPagamento(FormaPagamento.DEBITO, Dinheiro.de("44.85"), AUTOR, SESSAO, AGORA);
        comanda.fechar(AUTOR, Optional.empty(), Optional.empty(), SESSAO, AGORA);
        assertThat(comanda.getFechamentos()).isEqualTo(2);
    }

    @Test
    void naoReabreEmOutraSessaoDeCaixa() {
        comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("44.85"), AUTOR, SESSAO, AGORA);
        comanda.fechar(AUTOR, Optional.empty(), Optional.empty(), SESSAO, AGORA);

        assertThatThrownBy(() -> comanda.reabrir("Engano", UUID.randomUUID()))
                .isInstanceOfSatisfying(
                        ErroNegocioException.class,
                        e -> assertThat(e.codigo()).isEqualTo(CodigoErro.REABERTURA_FORA_DA_SESSAO));
        assertThat(comanda.getStatus()).isEqualTo(StatusComanda.FECHADA);
    }

    @Test
    void soReabreComandaFechadaEComMotivo() {
        assertThatThrownBy(() -> comanda.reabrir("Engano", SESSAO))
                .isInstanceOfSatisfying(
                        ErroNegocioException.class,
                        e -> assertThat(e.codigo()).isEqualTo(CodigoErro.COMANDA_NAO_FECHADA));

        comanda.registrarPagamento(FormaPagamento.PIX, Dinheiro.de("44.85"), AUTOR, SESSAO, AGORA);
        comanda.fechar(AUTOR, Optional.empty(), Optional.empty(), SESSAO, AGORA);
        assertThatThrownBy(() -> comanda.reabrir(" ", SESSAO))
                .isInstanceOfSatisfying(
                        ErroNegocioException.class,
                        e -> assertThat(e.codigo()).isEqualTo(CodigoErro.REQUISICAO_INVALIDA));
    }
}
