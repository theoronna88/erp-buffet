package com.suxberger.erp.hardware.balanca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.hardware.balanca.DetectorDePesagem.PesagemPronta;
import com.suxberger.erp.hardware.balanca.DetectorDePesagem.Situacao;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DetectorDePesagemTest {

    private final DetectorDePesagem detector = new DetectorDePesagem(20, 3);

    @Test
    void tresLeiturasEstaveisIguaisDepoisDoZeroLancamUmaPesagem() {
        List<PesagemPronta> prontas = enviar(zero(), instavel(), estavel(520), estavel(520), estavel(520));

        assertThat(prontas).containsExactly(new PesagemPronta(520));
        assertThat(detector.situacao()).isEqualTo(Situacao.AGUARDANDO_ZERO);
    }

    @Test
    void mesmoPratoParadoNaBalancaNaoGeraSegundaPesagem() {
        List<PesagemPronta> prontas = enviar(
                zero(),
                estavel(520),
                estavel(520),
                estavel(520),
                estavel(520),
                estavel(520),
                estavel(520),
                estavel(520));

        assertThat(prontas).hasSize(1);
    }

    @Test
    void retirarZerarEPesarDeNovoGeraOutraPesagem() {
        List<PesagemPronta> prontas = enviar(
                zero(),
                estavel(520),
                estavel(520),
                estavel(520),
                instavel(),
                zero(),
                estavel(610),
                estavel(610),
                estavel(610));

        assertThat(prontas).containsExactly(new PesagemPronta(520), new PesagemPronta(610));
    }

    @Test
    void semPassarPorZeroOutroPratoNaoELancado() {
        List<PesagemPronta> prontas = enviar(
                zero(), estavel(520), estavel(520), estavel(520), instavel(), estavel(900), estavel(900), estavel(900));

        assertThat(prontas).containsExactly(new PesagemPronta(520));
    }

    @Test
    void pratoJaNaBalancaAoAbrirNaoEhLancado() {
        assertThat(enviar(estavel(520), estavel(520), estavel(520), estavel(520)))
                .isEmpty();
        assertThat(detector.situacao()).isEqualTo(Situacao.AGUARDANDO_ZERO);
    }

    @Test
    void pesoAbaixoDoMinimoContaComoZero() {
        List<PesagemPronta> prontas = enviar(estavel(5), estavel(19), estavel(19), estavel(19));

        assertThat(prontas).isEmpty();
        assertThat(detector.situacao()).isEqualTo(Situacao.PRONTO);
    }

    @Test
    void pesoOscilandoNaoEhEstavel() {
        List<PesagemPronta> prontas =
                enviar(zero(), estavel(520), estavel(522), estavel(520), estavel(522), estavel(520));

        assertThat(prontas).isEmpty();
        assertThat(detector.situacao()).isEqualTo(Situacao.ESTABILIZANDO);
    }

    @Test
    void leituraInstavelNoMeioReiniciaAContagem() {
        List<PesagemPronta> prontas =
                enviar(zero(), estavel(520), estavel(520), instavel(), estavel(520), estavel(520));

        assertThat(prontas).isEmpty();
        assertThat(enviar(estavel(520))).containsExactly(new PesagemPronta(520));
    }

    @Test
    void errosDaBalancaReiniciamAContagemSemRearmar() {
        List<PesagemPronta> prontas = enviar(
                zero(),
                estavel(520),
                estavel(520),
                new LeituraPeso.SemResposta(),
                estavel(520),
                estavel(520),
                new LeituraPeso.Sobrecarga(),
                estavel(520),
                estavel(520),
                estavel(520));

        assertThat(prontas).containsExactly(new PesagemPronta(520));
    }

    @Test
    void negativoContaComoPassagemPorZero() {
        List<PesagemPronta> prontas = enviar(
                zero(),
                estavel(520),
                estavel(520),
                estavel(520),
                new LeituraPeso.Negativo(),
                estavel(300),
                estavel(300),
                estavel(300));

        assertThat(prontas).containsExactly(new PesagemPronta(520), new PesagemPronta(300));
    }

    @Test
    void comUmaLeituraEstavelLancaNaPrimeira() {
        DetectorDePesagem imediato = new DetectorDePesagem(20, 1);
        imediato.receber(zero());

        assertThat(imediato.receber(estavel(100))).contains(new PesagemPronta(100));
    }

    @Test
    void parametrosInvalidosSaoRecusados() {
        assertThatThrownBy(() -> new DetectorDePesagem(0, 3)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DetectorDePesagem(20, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    private List<PesagemPronta> enviar(LeituraPeso... leituras) {
        List<PesagemPronta> prontas = new ArrayList<>();
        for (LeituraPeso leitura : leituras) {
            detector.receber(leitura).ifPresent(prontas::add);
        }
        return prontas;
    }

    private static LeituraPeso zero() {
        return new LeituraPeso.Estavel(0);
    }

    private static LeituraPeso estavel(int gramas) {
        return new LeituraPeso.Estavel(gramas);
    }

    private static LeituraPeso instavel() {
        return new LeituraPeso.Instavel();
    }

    @SuppressWarnings("unused")
    private static Optional<PesagemPronta> nada() {
        return Optional.empty();
    }
}
