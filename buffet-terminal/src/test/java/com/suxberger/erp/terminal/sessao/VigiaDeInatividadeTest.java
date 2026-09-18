package com.suxberger.erp.terminal.sessao;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.terminal.Fixtures;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class VigiaDeInatividadeTest {

    private Instant agora = Instant.parse("2026-09-18T12:00:00Z");
    private final Clock relogio = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    };
    private final SessaoOperador sessao = new SessaoOperador();
    private final VigiaDeInatividade vigia = new VigiaDeInatividade(sessao, relogio);

    @Test
    void semAtividadePeloTempoConfiguradoBloqueiaASessao() {
        sessao.iniciar(Fixtures.sessao("Ana", Permissao.OPERAR_CAIXA));
        vigia.definirLimite(Duration.ofSeconds(300));
        vigia.registrarAtividade();

        agora = agora.plusSeconds(299);
        vigia.verificar();
        assertThat(sessao.bloqueadaProperty().get()).isFalse();

        agora = agora.plusSeconds(1);
        vigia.verificar();
        assertThat(sessao.bloqueadaProperty().get()).isTrue();
        assertThat(sessao.logado())
                .as("a sessão continua; só a tela fica bloqueada")
                .isTrue();
    }

    @Test
    void atividadeReiniciaAContagem() {
        sessao.iniciar(Fixtures.sessao("Ana"));
        vigia.definirLimite(Duration.ofSeconds(60));

        agora = agora.plusSeconds(50);
        vigia.registrarAtividade();
        agora = agora.plusSeconds(50);
        vigia.verificar();

        assertThat(sessao.bloqueadaProperty().get()).isFalse();
    }

    @Test
    void limiteZeroDesligaOBloqueio() {
        sessao.iniciar(Fixtures.sessao("Ana"));
        vigia.definirLimite(Duration.ZERO);

        agora = agora.plusSeconds(100_000);
        vigia.verificar();

        assertThat(sessao.bloqueadaProperty().get()).isFalse();
    }

    @Test
    void novoLoginDesbloqueiaEMantemSoOTokenNovo() {
        sessao.iniciar(Fixtures.sessao("Ana"));
        sessao.bloquear();

        sessao.iniciar(Fixtures.sessao("Bia", Permissao.OPERAR_BALANCA));

        assertThat(sessao.bloqueadaProperty().get()).isFalse();
        assertThat(sessao.token()).hasValue("token-Bia");
        assertThat(sessao.tem(Permissao.OPERAR_BALANCA)).isTrue();
    }
}
