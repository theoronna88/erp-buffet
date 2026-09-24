package com.suxberger.erp.terminal.hardware;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.ModoImpressao;
import com.suxberger.erp.contrato.hardware.TipoImpressora;
import com.suxberger.erp.hardware.ErroDeHardware;
import com.suxberger.erp.hardware.impressao.ImpressoraArquivo;
import com.suxberger.erp.hardware.impressao.ImpressoraEscPosRede;
import com.suxberger.erp.hardware.impressao.ImpressoraEscPosSerial;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FabricaPadraoTest {

    @TempDir
    Path pasta;

    private static final Impressora REDE = new Impressora(
            UUID.randomUUID(),
            "Térmica Caixa",
            TipoImpressora.TERMICA_REDE,
            true,
            "192.168.0.50",
            9100,
            null,
            null,
            null,
            48,
            true,
            true);

    private static final Impressora SERIAL = new Impressora(
            UUID.randomUUID(),
            "Térmica Balança",
            TipoImpressora.TERMICA_SERIAL,
            true,
            null,
            null,
            UUID.randomUUID(),
            "COM4",
            9600,
            48,
            true,
            false);

    @Test
    void modoRealUsaEscPosPelaRedeOuPelaPortaCom() {
        FabricaPadrao fabrica = new FabricaPadrao(pasta);

        assertThat(fabrica.termica(REDE, ModoImpressao.REAL)).isInstanceOf(ImpressoraEscPosRede.class);
        assertThat(fabrica.termica(SERIAL, ModoImpressao.REAL)).isInstanceOf(ImpressoraEscPosSerial.class);
    }

    @Test
    void modoSimuladoGravaEmArquivo() {
        FabricaPadrao fabrica = new FabricaPadrao(pasta);

        assertThat(fabrica.termica(REDE, ModoImpressao.SIMULADA)).isInstanceOf(ImpressoraArquivo.class);
        assertThat(fabrica.termica(SERIAL, ModoImpressao.SIMULADA)).isInstanceOf(ImpressoraArquivo.class);
    }

    @Test
    void a4RealAindaNaoIntegrada() {
        assertThatThrownBy(() -> new FabricaPadrao(pasta).a4(REDE, ModoImpressao.REAL))
                .isInstanceOf(ErroDeHardware.class);
    }
}
