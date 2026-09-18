package com.suxberger.erp.hardware.impressao;

import com.suxberger.erp.hardware.impressao.DocumentoImpressao.Alinhamento;
import java.util.ArrayList;
import java.util.List;

/** Converte o documento em texto monoespaçado com a largura da térmica (colunas). */
public final class RenderizadorTexto {

    private RenderizadorTexto() {}

    public static String renderizar(DocumentoImpressao documento, int colunas) {
        List<String> linhas = new ArrayList<>();
        for (DocumentoImpressao.Elemento elemento : documento.elementos()) {
            switch (elemento) {
                case DocumentoImpressao.Texto t ->
                    quebrar(t.grande() ? t.conteudo().toUpperCase() : t.conteudo(), colunas)
                            .forEach(l -> linhas.add(alinhar(l, t.alinhamento(), colunas)));
                case DocumentoImpressao.DuasColunas c -> linhas.add(duasColunas(c.esquerda(), c.direita(), colunas));
                case DocumentoImpressao.Separador s -> linhas.add("-".repeat(colunas));
                case DocumentoImpressao.LinhaEmBranco b -> linhas.add("");
                case DocumentoImpressao.CodigoDeBarras b ->
                    linhas.add(alinhar("|| " + b.conteudo() + " ||", Alinhamento.CENTRO, colunas));
                case DocumentoImpressao.QrCode q ->
                    linhas.add(alinhar("[QR] " + q.conteudo(), Alinhamento.CENTRO, colunas));
                case DocumentoImpressao.Corte c -> linhas.add("✂" + "-".repeat(colunas - 1));
            }
        }
        return String.join("\n", linhas) + "\n";
    }

    static String duasColunas(String esquerda, String direita, int colunas) {
        int espaco = colunas - direita.length() - 1;
        String inicio = esquerda.length() > espaco ? esquerda.substring(0, Math.max(espaco, 0)) : esquerda;
        return inicio + " ".repeat(Math.max(colunas - inicio.length() - direita.length(), 1)) + direita;
    }

    private static List<String> quebrar(String texto, int colunas) {
        List<String> partes = new ArrayList<>();
        String resto = texto;
        while (resto.length() > colunas) {
            int corte = resto.lastIndexOf(' ', colunas);
            corte = corte <= 0 ? colunas : corte;
            partes.add(resto.substring(0, corte).strip());
            resto = resto.substring(corte).strip();
        }
        partes.add(resto);
        return partes;
    }

    private static String alinhar(String texto, Alinhamento alinhamento, int colunas) {
        int sobra = Math.max(colunas - texto.length(), 0);
        return switch (alinhamento) {
            case ESQUERDA -> texto;
            case DIREITA -> " ".repeat(sobra) + texto;
            case CENTRO -> " ".repeat(sobra / 2) + texto;
        };
    }
}
