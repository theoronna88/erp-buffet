package com.suxberger.erp.hardware.balanca;

import java.util.Optional;

/**
 * Decide quando uma pesagem está pronta para ser lançada (seção 12.1 do plano): {@code K} leituras estáveis iguais
 * seguidas, acima do peso mínimo. Depois de uma pesagem, só volta a armar quando a balança passa por zero (leitura
 * estável abaixo do mínimo ou negativa): é o que impede lançar duas vezes o mesmo prato parado na balança.
 *
 * <p>Começa desarmado: um prato já na balança quando o terminal abre não é lançado sozinho. Não é thread-safe; use
 * numa única thread (a da balança).
 */
public class DetectorDePesagem {

    /** Situação para a tela de pesagem. */
    public enum Situacao {
        /** Espera a balança passar por zero (depois de uma pesagem, ou ao abrir). */
        AGUARDANDO_ZERO,
        /** Balança zerada, pronta para o próximo prato. */
        PRONTO,
        /** Prato na balança, esperando estabilizar. */
        ESTABILIZANDO
    }

    public record PesagemPronta(int gramas) {}

    private final int pesoMinimoGramas;
    private final int leiturasEstaveis;

    private boolean armado;
    private int ultimoPeso = -1;
    private int iguaisSeguidas;
    private Situacao situacao = Situacao.AGUARDANDO_ZERO;

    public DetectorDePesagem(int pesoMinimoGramas, int leiturasEstaveis) {
        if (pesoMinimoGramas < 1 || leiturasEstaveis < 1) {
            throw new IllegalArgumentException("Peso mínimo e leituras estáveis precisam ser positivos");
        }
        this.pesoMinimoGramas = pesoMinimoGramas;
        this.leiturasEstaveis = leiturasEstaveis;
    }

    public Optional<PesagemPronta> receber(LeituraPeso leitura) {
        switch (leitura) {
            case LeituraPeso.Estavel(int gramas) when gramas < pesoMinimoGramas -> zerou();
            case LeituraPeso.Negativo n -> zerou();
            case LeituraPeso.Estavel(int gramas) -> {
                return estavel(gramas);
            }
            case LeituraPeso.Instavel i -> interromper();
            case LeituraPeso.Sobrecarga s -> interromper();
            case LeituraPeso.SemResposta s -> interromper();
        }
        return Optional.empty();
    }

    public Situacao situacao() {
        return situacao;
    }

    private Optional<PesagemPronta> estavel(int gramas) {
        if (!armado) {
            return Optional.empty();
        }
        iguaisSeguidas = gramas == ultimoPeso ? iguaisSeguidas + 1 : 1;
        ultimoPeso = gramas;
        situacao = Situacao.ESTABILIZANDO;
        if (iguaisSeguidas < leiturasEstaveis) {
            return Optional.empty();
        }
        armado = false;
        reiniciarContagem();
        situacao = Situacao.AGUARDANDO_ZERO;
        return Optional.of(new PesagemPronta(gramas));
    }

    private void zerou() {
        armado = true;
        reiniciarContagem();
        situacao = Situacao.PRONTO;
    }

    private void interromper() {
        reiniciarContagem();
        if (armado) {
            situacao = Situacao.ESTABILIZANDO;
        }
    }

    private void reiniciarContagem() {
        ultimoPeso = -1;
        iguaisSeguidas = 0;
    }
}
