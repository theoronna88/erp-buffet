package com.suxberger.erp.hardware.balanca;

import java.util.List;
import java.util.Random;

/**
 * Imita o uso real de uma balança de buffet para testar sem equipamento: balança zerada, prato colocado (algumas
 * leituras instáveis), peso estável sorteado da lista por alguns segundos, prato retirado, zero de novo. De vez em
 * quando, uma leitura de erro, para exercitar as telas de erro.
 *
 * <p>Com a mesma semente, a sequência é sempre a mesma (testes).
 */
public class CicloDePesagemSimulado implements BalancaSimulada.FonteDeLeituras {

    /** Quantas leituras cada fase dura (com leitura a cada 200 ms: 2 s zerada, 0,6 s mexendo, 3 s estável). */
    public record Duracoes(int zero, int colocando, int estavel, int retirando) {
        public static final Duracoes PADRAO = new Duracoes(10, 3, 15, 2);
    }

    private enum Fase {
        ZERO,
        COLOCANDO,
        ESTAVEL,
        RETIRANDO
    }

    private final List<Integer> pesos;
    private final Random aleatorio;
    private final double chanceErro;
    private final Duracoes duracoes;

    private Fase fase = Fase.ZERO;
    private int leiturasNaFase;
    private int pesoAtual;

    public CicloDePesagemSimulado(List<Integer> pesos, Long semente, double chanceErro, Duracoes duracoes) {
        if (pesos.isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos um peso para a balança simulada");
        }
        this.pesos = List.copyOf(pesos);
        this.aleatorio = semente == null ? new Random() : new Random(semente);
        this.chanceErro = chanceErro;
        this.duracoes = duracoes;
    }

    @Override
    public synchronized LeituraPeso get() {
        if (chanceErro > 0 && aleatorio.nextDouble() < chanceErro) {
            return aleatorio.nextBoolean() ? new LeituraPeso.SemResposta() : new LeituraPeso.Sobrecarga();
        }
        LeituraPeso leitura =
                switch (fase) {
                    case ZERO -> new LeituraPeso.Estavel(0);
                    case COLOCANDO, RETIRANDO -> new LeituraPeso.Instavel();
                    case ESTAVEL -> new LeituraPeso.Estavel(pesoAtual);
                };
        avancar();
        return leitura;
    }

    private void avancar() {
        leiturasNaFase++;
        int duracao =
                switch (fase) {
                    case ZERO -> duracoes.zero();
                    case COLOCANDO -> duracoes.colocando();
                    case ESTAVEL -> duracoes.estavel();
                    case RETIRANDO -> duracoes.retirando();
                };
        if (leiturasNaFase < duracao) {
            return;
        }
        leiturasNaFase = 0;
        fase = switch (fase) {
            case ZERO -> {
                pesoAtual = pesos.get(aleatorio.nextInt(pesos.size()));
                yield Fase.COLOCANDO;
            }
            case COLOCANDO -> Fase.ESTAVEL;
            case ESTAVEL -> Fase.RETIRANDO;
            case RETIRANDO -> Fase.ZERO;
        };
    }
}
