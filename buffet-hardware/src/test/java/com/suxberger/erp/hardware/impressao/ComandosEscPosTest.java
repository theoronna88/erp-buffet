package com.suxberger.erp.hardware.impressao;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ComandosEscPosTest {

    private static final byte ESC = 0x1B;
    private static final byte GS = 0x1D;

    @Test
    void iniciaAImpressoraNaPaginaDeCodigoPc850() {
        byte[] bytes = ComandosEscPos.documento(DocumentoImpressao.novo("t").construir(), 48, true);

        assertThat(bytes).containsExactly(ESC, '@', ESC, 't', 2);
    }

    @Test
    void acentosDoPortuguesSaemNaPaginaDeCodigo() {
        byte[] bytes = ComandosEscPos.documento(
                DocumentoImpressao.novo("t").texto("NÃO É ção").construir(), 48, false);

        assertThat(contem(bytes, bytesDe(0xC7))).as("Ã").isTrue();
        assertThat(contem(bytes, bytesDe(0x90))).as("É").isTrue();
        assertThat(contem(bytes, bytesDe(0x87, 0xC6))).as("çã").isTrue();
    }

    @Test
    void caracteresForaDaPaginaViramEquivalentesSimples() {
        assertThat(ComandosEscPos.codificar("12:00 — R$ 1,00 “ok” ő ✓"))
                .isEqualTo("12:00 - R$ 1,00 \"ok\" o ?".getBytes(StandardCharsets.US_ASCII));
    }

    @Test
    void negritoEDuasColunasNaLarguraDaImpressora() {
        byte[] bytes = ComandosEscPos.documento(
                DocumentoImpressao.novo("t").colunasNegrito("TOTAL", "R$ 10,00").construir(), 20, false);

        byte[] esperado = concatenar(
                bytesDe(ESC, 'E', 1),
                "TOTAL       R$ 10,00\n".getBytes(StandardCharsets.US_ASCII),
                bytesDe(ESC, 'E', 0));
        assertThat(contem(bytes, esperado)).isTrue();
    }

    @Test
    void fonteGrandeUsaMetadeDasColunasEVoltaAoNormal() {
        byte[] bytes = ComandosEscPos.documento(
                DocumentoImpressao.novo("t").destaque("comanda 123").construir(), 20, false);

        byte[] esperado = concatenar(
                bytesDe(GS, '!', 0x11),
                " COMANDA\n".getBytes(StandardCharsets.US_ASCII),
                "   123\n".getBytes(StandardCharsets.US_ASCII),
                bytesDe(GS, '!', 0));
        assertThat(contem(bytes, esperado)).isTrue();
    }

    @Test
    void corteSoQuandoAImpressoraTemGuilhotina() {
        DocumentoImpressao documento = DocumentoImpressao.novo("t").corte().construir();

        byte[] comCorte = ComandosEscPos.documento(documento, 48, true);
        byte[] semCorte = ComandosEscPos.documento(documento, 48, false);

        assertThat(contem(comCorte, bytesDe(ESC, 'd', 4, GS, 'V', 1))).isTrue();
        assertThat(contem(semCorte, bytesDe(ESC, 'd', 4))).isTrue();
        assertThat(contem(semCorte, bytesDe(GS, 'V'))).isFalse();
    }

    @Test
    void qrCodeInformaOTamanhoDosDados() {
        byte[] bytes = ComandosEscPos.documento(
                DocumentoImpressao.novo("t").qrCode("abc").construir(), 48, false);

        assertThat(contem(bytes, concatenar(bytesDe(GS, '(', 'k', 6, 0, '1', 'P', '0'), "abc".getBytes())))
                .isTrue();
        assertThat(contem(bytes, bytesDe(GS, '(', 'k', 3, 0, '1', 'Q', '0'))).isTrue();
    }

    @Test
    void codigoDeBarrasEmCode128() {
        byte[] bytes = ComandosEscPos.documento(
                DocumentoImpressao.novo("t").codigoDeBarras("123").construir(), 48, false);

        assertThat(contem(bytes, concatenar(bytesDe(GS, 'k', 73, 5), "{B123".getBytes())))
                .isTrue();
    }

    @Test
    void pulsoDaGaveta() {
        assertThat(ComandosEscPos.abrirGaveta()).containsExactly(ESC, 'p', 0, 25, 250);
    }

    static byte[] bytesDe(int... valores) {
        byte[] bytes = new byte[valores.length];
        for (int i = 0; i < valores.length; i++) {
            bytes[i] = (byte) valores[i];
        }
        return bytes;
    }

    private static byte[] concatenar(byte[]... partes) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        for (byte[] parte : partes) {
            saida.writeBytes(parte);
        }
        return saida.toByteArray();
    }

    private static boolean contem(byte[] bytes, byte[] trecho) {
        for (int i = 0; i + trecho.length <= bytes.length; i++) {
            int j = 0;
            while (j < trecho.length && bytes[i + j] == trecho[j]) {
                j++;
            }
            if (j == trecho.length) {
                return true;
            }
        }
        return false;
    }
}
