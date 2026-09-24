package com.suxberger.erp.hardware.impressao;

import com.suxberger.erp.hardware.impressao.DocumentoImpressao.Alinhamento;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;

/**
 * Converte o documento nos bytes ESC/POS de uma térmica (Epson, Elgin, Bematech e compatíveis). Função pura: quem
 * envia os bytes é a {@link ImpressoraEscPos}.
 *
 * <p>Texto na página de código PC850, que tem todos os acentos do português; o que ela não tiver sai sem acento ou
 * como {@code ?}. A fonte grande dobra altura e largura, então cabe metade das colunas por linha.
 */
public final class ComandosEscPos {

    private static final byte ESC = 0x1B;
    private static final byte GS = 0x1D;
    private static final byte LF = 0x0A;

    /** PC850 (multilíngue): {@code ESC t 2} na tabela da Epson, seguida pelos compatíveis. */
    static final Charset PAGINA_DE_CODIGO = Charset.forName("IBM850");

    private static final byte NUMERO_DA_PAGINA = 2;

    /** Linhas de avanço antes do corte, para o fim do texto passar da lâmina. */
    private static final int AVANCO_ANTES_DO_CORTE = 4;

    private ComandosEscPos() {}

    public static byte[] documento(DocumentoImpressao documento, int colunas, boolean cortarPapel) {
        Saida saida = new Saida();
        saida.bytes(ESC, '@');
        saida.bytes(ESC, 't', NUMERO_DA_PAGINA);
        for (DocumentoImpressao.Elemento elemento : documento.elementos()) {
            switch (elemento) {
                case DocumentoImpressao.Texto t -> texto(saida, t, colunas);
                case DocumentoImpressao.DuasColunas c -> {
                    negrito(saida, c.negrito());
                    saida.linha(RenderizadorTexto.duasColunas(c.esquerda(), c.direita(), colunas));
                    negrito(saida, false);
                }
                case DocumentoImpressao.Separador s -> saida.linha("-".repeat(colunas));
                case DocumentoImpressao.LinhaEmBranco b -> saida.bytes(LF);
                case DocumentoImpressao.CodigoDeBarras b -> codigoDeBarras(saida, b.conteudo());
                case DocumentoImpressao.QrCode q -> qrCode(saida, q.conteudo());
                case DocumentoImpressao.Corte c -> corte(saida, cortarPapel);
            }
        }
        return saida.toByteArray();
    }

    /** Pulso no pino 2 do conector da gaveta ({@code ESC p 0 25 250}: 50 ms ligado, 500 ms desligado). */
    public static byte[] abrirGaveta() {
        return new byte[] {ESC, 'p', 0, 25, (byte) 250};
    }

    private static void texto(Saida saida, DocumentoImpressao.Texto texto, int colunas) {
        int largura = texto.grande() ? Math.max(colunas / 2, 1) : colunas;
        negrito(saida, texto.negrito());
        if (texto.grande()) {
            saida.bytes(GS, '!', 0x11);
        }
        String conteudo = texto.grande() ? texto.conteudo().toUpperCase() : texto.conteudo();
        for (String linha : RenderizadorTexto.quebrar(conteudo, largura)) {
            saida.linha(RenderizadorTexto.alinhar(linha, texto.alinhamento(), largura));
        }
        if (texto.grande()) {
            saida.bytes(GS, '!', 0);
        }
        negrito(saida, false);
    }

    private static void negrito(Saida saida, boolean ligado) {
        saida.bytes(ESC, 'E', ligado ? 1 : 0);
    }

    /** CODE128 (conjunto B), com o número impresso embaixo. */
    private static void codigoDeBarras(Saida saida, String conteudo) {
        byte[] dados = ("{B" + soAscii(conteudo)).getBytes(StandardCharsets.US_ASCII);
        alinhar(saida, Alinhamento.CENTRO);
        saida.bytes(GS, 'h', 80);
        saida.bytes(GS, 'w', 2);
        saida.bytes(GS, 'H', 2);
        saida.bytes(GS, 'k', 73, Math.min(dados.length, 255));
        saida.write(dados, 0, Math.min(dados.length, 255));
        saida.bytes(LF);
        alinhar(saida, Alinhamento.ESQUERDA);
    }

    /** QR Code modelo 2, módulo de 6 pontos, correção M. */
    private static void qrCode(Saida saida, String conteudo) {
        byte[] dados = conteudo.getBytes(StandardCharsets.UTF_8);
        int tamanho = dados.length + 3;
        alinhar(saida, Alinhamento.CENTRO);
        saida.bytes(GS, '(', 'k', 4, 0, '1', 'A', '2', 0);
        saida.bytes(GS, '(', 'k', 3, 0, '1', 'C', 6);
        saida.bytes(GS, '(', 'k', 3, 0, '1', 'E', '1');
        saida.bytes(GS, '(', 'k', tamanho & 0xFF, (tamanho >> 8) & 0xFF, '1', 'P', '0');
        saida.write(dados, 0, dados.length);
        saida.bytes(GS, '(', 'k', 3, 0, '1', 'Q', '0');
        saida.bytes(LF);
        alinhar(saida, Alinhamento.ESQUERDA);
    }

    private static void corte(Saida saida, boolean cortarPapel) {
        saida.bytes(ESC, 'd', AVANCO_ANTES_DO_CORTE);
        if (cortarPapel) {
            saida.bytes(GS, 'V', 1);
        }
    }

    private static void alinhar(Saida saida, Alinhamento alinhamento) {
        saida.bytes(
                ESC,
                'a',
                switch (alinhamento) {
                    case ESQUERDA -> 0;
                    case CENTRO -> 1;
                    case DIREITA -> 2;
                });
    }

    /** Texto na página de código da impressora; o que não existir nela sai sem acento ou como {@code ?}. */
    static byte[] codificar(String texto) {
        CharsetEncoder codificador = PAGINA_DE_CODIGO.newEncoder();
        StringBuilder convertido = new StringBuilder(texto.length());
        texto.codePoints().forEach(c -> convertido.append(converter(c, codificador)));
        return convertido.toString().getBytes(PAGINA_DE_CODIGO);
    }

    private static String converter(int caractere, CharsetEncoder codificador) {
        String original = Character.toString(caractere);
        return switch (caractere) {
            case ' ', ' ' -> " ";
            case '—', '–' -> "-";
            case '“', '”' -> "\"";
            case '‘', '’' -> "'";
            case '…' -> "...";
            default -> {
                if (codificador.canEncode(original)) {
                    yield original;
                }
                String semAcento =
                        Normalizer.normalize(original, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
                yield !semAcento.isEmpty() && codificador.canEncode(semAcento) ? semAcento : "?";
            }
        };
    }

    private static String soAscii(String texto) {
        return texto.replaceAll("[^\\x20-\\x7E]", "");
    }

    private static final class Saida extends ByteArrayOutputStream {

        void bytes(int... valores) {
            for (int valor : valores) {
                write(valor);
            }
        }

        void linha(String texto) {
            byte[] codificado = codificar(texto);
            write(codificado, 0, codificado.length);
            write(LF);
        }
    }
}
