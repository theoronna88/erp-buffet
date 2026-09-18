package com.suxberger.erp.terminal.impressao;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** PDF mínimo de uma página A4 com linhas de texto (página de teste da impressora A4). */
public final class PdfSimples {

    private PdfSimples() {}

    public static byte[] umaPagina(List<String> linhas) {
        StringBuilder conteudo = new StringBuilder("BT /F1 14 Tf 60 780 Td 18 TL\n");
        for (String linha : linhas) {
            conteudo.append('(').append(escapar(linha)).append(") '\n");
        }
        conteudo.append("ET");
        byte[] fluxo = conteudo.toString().getBytes(StandardCharsets.ISO_8859_1);

        List<String> objetos = List.of(
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R"
                        + " /Resources << /Font << /F1 5 0 R >> >> >>",
                "<< /Length " + fluxo.length + " >>\nstream\n" + new String(fluxo, StandardCharsets.ISO_8859_1)
                        + "\nendstream",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>");

        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        List<Integer> posicoes = new ArrayList<>();
        escrever(saida, "%PDF-1.4\n");
        for (int i = 0; i < objetos.size(); i++) {
            posicoes.add(saida.size());
            escrever(saida, (i + 1) + " 0 obj\n" + objetos.get(i) + "\nendobj\n");
        }
        int xref = saida.size();
        StringBuilder tabela = new StringBuilder("xref\n0 " + (objetos.size() + 1) + "\n0000000000 65535 f \n");
        posicoes.forEach(p -> tabela.append(String.format("%010d 00000 n \n", p)));
        tabela.append("trailer\n<< /Size ")
                .append(objetos.size() + 1)
                .append(" /Root 1 0 R >>\nstartxref\n")
                .append(xref)
                .append("\n%%EOF\n");
        escrever(saida, tabela.toString());
        return saida.toByteArray();
    }

    private static String escapar(String texto) {
        return texto.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private static void escrever(ByteArrayOutputStream saida, String texto) {
        saida.writeBytes(texto.getBytes(StandardCharsets.ISO_8859_1));
    }
}
