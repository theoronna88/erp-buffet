package com.suxberger.erp.hardware.balanca;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RespostaUranoTest {

    private static Optional<LeituraPeso> interpretar(String resposta) {
        return RespostaUrano.interpretar(resposta.getBytes(StandardCharsets.ISO_8859_1));
    }

    @Test
    void pesoComRotuloEMarcaDeEstavel() {
        assertThat(interpretar(" * PESO: 0,520kg")).contains(new LeituraPeso.Estavel(520));
        assertThat(interpretar(" * PESO: 5,10kg")).contains(new LeituraPeso.Estavel(5100));
    }

    @Test
    void semMarcaDeEstavelEInstavel() {
        assertThat(interpretar("   PESO: 0,520kg")).contains(new LeituraPeso.Instavel());
    }

    @Test
    void ignoraSequenciasDeMostrador() {
        String resposta = "\u001BT1\u001BA13\u001BN0\u001BS2\u001BD4\u001BQ193\u001BB * PESO: 5,10kg\u001BE\u001BP0";

        assertThat(interpretar(resposta)).contains(new LeituraPeso.Estavel(5100));
    }

    @Test
    void protocoloUseCb2() {
        assertThat(interpretar("PESO L: 1.250 kg")).contains(new LeituraPeso.Estavel(1250));
    }

    @Test
    void protocoloUseP2SoComOPeso() {
        assertThat(interpretar("  0,245kg")).contains(new LeituraPeso.Estavel(245));
        assertThat(interpretar("  00245kg")).contains(new LeituraPeso.Estavel(245));
    }

    @Test
    void pesoNegativo() {
        assertThat(interpretar(" * PESO: -0,015kg")).contains(new LeituraPeso.Negativo());
        assertThat(interpretar(" -0,015kg")).contains(new LeituraPeso.Negativo());
    }

    @Test
    void respostaIncompletaAindaNaoTemLeitura() {
        assertThat(interpretar(" * PESO: 0,52")).isEmpty();
        assertThat(interpretar("TARA: 0,000kg")).isEmpty();
        assertThat(interpretar("")).isEmpty();
    }

    @Test
    void usaOPesoENaoATara() {
        assertThat(interpretar("TARA: 0,100kg * PESO: 0,420kg")).contains(new LeituraPeso.Estavel(420));
    }
}
