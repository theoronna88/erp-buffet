package com.suxberger.erp.hardware.impressao;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RenderizadorTextoTest {

    @Test
    void renderizaNaLarguraDaTermica() {
        DocumentoImpressao documento = DocumentoImpressao.novo("teste")
                .destaque("Não é documento fiscal")
                .separador()
                .colunas("Buffet por quilo", "R$ 36,35")
                .corte()
                .construir();

        String[] linhas = RenderizadorTexto.renderizar(documento, 32).split("\n");

        assertThat(linhas[0]).isEqualTo("     NÃO É DOCUMENTO FISCAL");
        assertThat(linhas[1]).isEqualTo("-".repeat(32));
        assertThat(linhas[2]).hasSize(32).startsWith("Buffet por quilo").endsWith("R$ 36,35");
        assertThat(linhas[3]).startsWith("✂");
    }

    @Test
    void duasColunasCortaOTextoDaEsquerdaQuandoNaoCabe() {
        assertThat(RenderizadorTexto.duasColunas("Descrição muito comprida demais", "R$ 1,00", 20))
                .hasSize(20)
                .endsWith(" R$ 1,00");
    }

    @Test
    void textoLongoQuebraEmPalavras() {
        String texto = RenderizadorTexto.renderizar(
                DocumentoImpressao.novo("t").texto("um dois tres quatro cinco").construir(), 10);

        assertThat(texto.split("\n")).containsExactly("um dois", "tres", "quatro", "cinco");
    }
}
