package com.suxberger.erp.hardware.balanca;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class QuadroPrt1Test {

    private static byte[] quadro(String conteudo) {
        return ("\u0002" + conteudo + "\u0003").getBytes(StandardCharsets.US_ASCII);
    }

    @Test
    void pesoEstavelEmGramas() {
        assertThat(QuadroPrt1.interpretar(quadro("00520"))).contains(new LeituraPeso.Estavel(520));
        assertThat(QuadroPrt1.interpretar(quadro("00000"))).contains(new LeituraPeso.Estavel(0));
        assertThat(QuadroPrt1.interpretar(quadro("15000"))).contains(new LeituraPeso.Estavel(15000));
    }

    @Test
    void pesoComPontoDecimalEmQuilos() {
        assertThat(QuadroPrt1.interpretar(quadro("0.520"))).contains(new LeituraPeso.Estavel(520));
        assertThat(QuadroPrt1.interpretar(quadro("01,250"))).contains(new LeituraPeso.Estavel(1250));
    }

    @Test
    void estados() {
        assertThat(QuadroPrt1.interpretar(quadro("IIIII"))).contains(new LeituraPeso.Instavel());
        assertThat(QuadroPrt1.interpretar(quadro("NNNNN"))).contains(new LeituraPeso.Negativo());
        assertThat(QuadroPrt1.interpretar(quadro("SSSSS"))).contains(new LeituraPeso.Sobrecarga());
    }

    @Test
    void conteudoInvalidoViraSemResposta() {
        assertThat(QuadroPrt1.interpretar(quadro("0A5?0"))).contains(new LeituraPeso.SemResposta());
        assertThat(QuadroPrt1.interpretar(quadro(""))).contains(new LeituraPeso.SemResposta());
        assertThat(QuadroPrt1.interpretar(quadro("IINNN"))).contains(new LeituraPeso.SemResposta());
    }

    @Test
    void ignoraLixoAntesDoQuadro() {
        byte[] bytes = "\u0000ÿxy\u0002005".getBytes(StandardCharsets.ISO_8859_1);
        byte[] comQuadro = new byte[bytes.length + quadro("00245").length];
        System.arraycopy(bytes, 0, comQuadro, 0, bytes.length);
        System.arraycopy(quadro("00245"), 0, comQuadro, bytes.length, quadro("00245").length);

        assertThat(QuadroPrt1.interpretar(comQuadro)).contains(new LeituraPeso.Estavel(245));
    }

    @Test
    void usaOUltimoQuadroCompleto() {
        byte[] primeiro = quadro("IIIII");
        byte[] segundo = quadro("00310");
        byte[] juntos = new byte[primeiro.length + segundo.length];
        System.arraycopy(primeiro, 0, juntos, 0, primeiro.length);
        System.arraycopy(segundo, 0, juntos, primeiro.length, segundo.length);

        assertThat(QuadroPrt1.interpretar(juntos)).contains(new LeituraPeso.Estavel(310));
    }

    @Test
    void quadroParcialAindaNaoTemLeitura() {
        byte[] completo = quadro("00520");

        assertThat(QuadroPrt1.interpretar(completo, 4)).isEqualTo(Optional.empty());
        assertThat(QuadroPrt1.interpretar(new byte[0])).isEmpty();
        assertThat(QuadroPrt1.interpretar("00520\u0003".getBytes(StandardCharsets.US_ASCII)))
                .isEmpty();
    }
}
