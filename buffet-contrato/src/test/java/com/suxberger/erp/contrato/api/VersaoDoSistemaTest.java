package com.suxberger.erp.contrato.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VersaoDoSistemaTest {

    private static VersaoDoSistema comInstalador(String versao) {
        return new VersaoDoSistema(versao, "ErpBuffet-Terminal-" + versao + ".exe", versao);
    }

    @Test
    void aceitaAMesmaVersaoPrincipalESecundaria() {
        assertThat(comInstalador("1.0.12").aceita("1.0.0-SNAPSHOT")).isTrue();
        assertThat(comInstalador("1.1.0").aceita("1.0.12")).isFalse();
        assertThat(comInstalador("1.1.0").aceita(VersaoDoSistema.DESENVOLVIMENTO))
                .isTrue();
    }

    @Test
    void instaladorMaisNovoEAtualizacao() {
        assertThat(comInstalador("1.0.12").temAtualizacaoPara("1.0.9")).isTrue();
        assertThat(comInstalador("1.0.3").temAtualizacaoPara("1.0.0-SNAPSHOT")).isTrue();
    }

    @Test
    void mesmaVersaoOuMaisAntigaNaoEAtualizacao() {
        assertThat(comInstalador("1.0.12").temAtualizacaoPara("1.0.12")).isFalse();
        assertThat(comInstalador("1.0.0-SNAPSHOT").temAtualizacaoPara("1.0.0-SNAPSHOT"))
                .isFalse();
        assertThat(comInstalador("1.0.9").temAtualizacaoPara("1.0.12")).isFalse();
    }

    @Test
    void semInstaladorOuTerminalDeDesenvolvimentoNaoAtualiza() {
        assertThat(new VersaoDoSistema("1.0.12", null, null).temAtualizacaoPara("1.0.1"))
                .isFalse();
        assertThat(comInstalador("1.0.12").temAtualizacaoPara(VersaoDoSistema.DESENVOLVIMENTO))
                .isFalse();
    }
}
