package com.suxberger.erp.hardware.impressao;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.hardware.ErroDeHardware;
import org.junit.jupiter.api.Test;

class ImpressoraEscPosSerialTest {

    @Test
    void portaQueNaoExisteViraErroVisivel() {
        var impressora = new ImpressoraEscPosSerial("Térmica Balança", "COM-QUE-NAO-EXISTE", 9600, 48, true);

        assertThatThrownBy(() -> impressora.imprimir(
                        DocumentoImpressao.novo("t").texto("oi").construir()))
                .isInstanceOf(ErroDeHardware.class)
                .hasMessageContaining("COM-QUE-NAO-EXISTE")
                .hasMessageContaining("Térmica Balança");
    }

    @Test
    void semPortaNaoCria() {
        assertThatThrownBy(() -> new ImpressoraEscPosSerial("Térmica Balança", null, 9600, 48, true))
                .isInstanceOf(ErroDeHardware.class)
                .hasMessageContaining("sem porta COM");
    }
}
