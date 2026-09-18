package com.suxberger.erp.contrato.hardware;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ConfiguracaoHardwareTest {

    @Test
    void terminalRecemPareadoNasceSemHardware() {
        ConfiguracaoHardware padrao = ConfiguracaoHardware.padrao();

        assertThat(padrao.balanca().tipo()).isEqualTo(TipoBalanca.NENHUMA);
        assertThat(padrao.impressao()).isEqualTo(new ConfiguracaoImpressao(null, null, null));
        assertThat(padrao.gaveta().impressoraId()).isNull();
    }

    @Test
    void soAA4NaoEhTermica() {
        assertThat(TipoImpressora.TERMICA_REDE.termica()).isTrue();
        assertThat(TipoImpressora.TERMICA_SERIAL.termica()).isTrue();
        assertThat(TipoImpressora.A4.termica()).isFalse();
    }
}
