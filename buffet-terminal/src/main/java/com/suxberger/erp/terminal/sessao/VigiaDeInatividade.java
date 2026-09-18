package com.suxberger.erp.terminal.sessao;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Bloqueio por inatividade (seção 11.5 do plano): sem toque, clique ou tecla por um tempo configurável, a sessão é
 * bloqueada e o login aparece por cima da tela atual. O tempo vem da configuração do terminal no servidor.
 */
public class VigiaDeInatividade {

    private final SessaoOperador sessao;
    private final Clock relogio;
    private volatile Instant ultimaAtividade;
    private volatile Duration limite = Duration.ZERO;

    public VigiaDeInatividade(SessaoOperador sessao, Clock relogio) {
        this.sessao = sessao;
        this.relogio = relogio;
        this.ultimaAtividade = relogio.instant();
    }

    /** {@code 0}: sem bloqueio por inatividade. */
    public void definirLimite(Duration limite) {
        this.limite = limite;
    }

    public void registrarAtividade() {
        ultimaAtividade = relogio.instant();
    }

    /** Chamado periodicamente na thread da interface. */
    public void verificar() {
        if (!limite.isZero()
                && sessao.logado()
                && !sessao.bloqueadaProperty().get()
                && Duration.between(ultimaAtividade, relogio.instant()).compareTo(limite) >= 0) {
            sessao.bloquear();
        }
    }
}
