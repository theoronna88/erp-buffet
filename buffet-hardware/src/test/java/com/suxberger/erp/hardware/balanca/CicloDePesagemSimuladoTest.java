package com.suxberger.erp.hardware.balanca;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.hardware.balanca.CicloDePesagemSimulado.Duracoes;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CicloDePesagemSimuladoTest {

    private static final List<Integer> PESOS = List.of(180, 320, 520, 740, 1050);

    @Test
    void mesmaSementeGeraAMesmaSequencia() {
        assertThat(leituras(new CicloDePesagemSimulado(PESOS, 42L, 0.1, Duracoes.PADRAO), 300))
                .isEqualTo(leituras(new CicloDePesagemSimulado(PESOS, 42L, 0.1, Duracoes.PADRAO), 300));
    }

    @Test
    void cicloPassaPorZeroInstavelEstavelEVolta() {
        List<LeituraPeso> leituras =
                leituras(new CicloDePesagemSimulado(List.of(520), 1L, 0, new Duracoes(2, 1, 3, 1)), 7);

        assertThat(leituras)
                .containsExactly(
                        new LeituraPeso.Estavel(0),
                        new LeituraPeso.Estavel(0),
                        new LeituraPeso.Instavel(),
                        new LeituraPeso.Estavel(520),
                        new LeituraPeso.Estavel(520),
                        new LeituraPeso.Estavel(520),
                        new LeituraPeso.Instavel());
    }

    @Test
    void pesosSaoSorteadosDaLista() {
        List<LeituraPeso> leituras = leituras(new CicloDePesagemSimulado(PESOS, 7L, 0, Duracoes.PADRAO), 2000);

        assertThat(leituras.stream()
                        .filter(l -> l instanceof LeituraPeso.Estavel e && e.gramas() > 0)
                        .map(l -> ((LeituraPeso.Estavel) l).gramas())
                        .distinct())
                .isSubsetOf(PESOS)
                .hasSizeGreaterThan(1);
    }

    @Test
    void comChanceDeErroApareceLeituraDeErro() {
        assertThat(leituras(new CicloDePesagemSimulado(PESOS, 3L, 0.2, Duracoes.PADRAO), 200))
                .anyMatch(l -> l instanceof LeituraPeso.SemResposta || l instanceof LeituraPeso.Sobrecarga);
        assertThat(leituras(new CicloDePesagemSimulado(PESOS, 3L, 0, Duracoes.PADRAO), 2000))
                .noneMatch(l -> l instanceof LeituraPeso.SemResposta || l instanceof LeituraPeso.Sobrecarga);
    }

    @Test
    void comODetectorCadaPratoViraExatamenteUmaPesagem() {
        CicloDePesagemSimulado ciclo = new CicloDePesagemSimulado(PESOS, 11L, 0, Duracoes.PADRAO);
        DetectorDePesagem detector = new DetectorDePesagem(20, 3);
        int ciclos = 10;
        int leiturasPorCiclo = 10 + 3 + 15 + 2;

        List<Integer> pesagens = new ArrayList<>();
        for (int i = 0; i < ciclos * leiturasPorCiclo; i++) {
            detector.receber(ciclo.get()).ifPresent(p -> pesagens.add(p.gramas()));
        }

        assertThat(pesagens).hasSize(ciclos).allSatisfy(g -> assertThat(PESOS).contains(g));
    }

    private static List<LeituraPeso> leituras(CicloDePesagemSimulado ciclo, int quantidade) {
        List<LeituraPeso> leituras = new ArrayList<>();
        for (int i = 0; i < quantidade; i++) {
            leituras.add(ciclo.get());
        }
        return leituras;
    }
}
