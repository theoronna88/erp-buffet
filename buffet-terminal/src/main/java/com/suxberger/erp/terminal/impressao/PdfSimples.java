package com.suxberger.erp.terminal.impressao;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * PDF A4 de texto simples (fonte monoespaçada), paginado: página de teste da A4 e relatórios. Sem dependências.
 */
public final class PdfSimples {

    static final int LINHAS_POR_PAGINA = 64;

    private PdfSimples() {}

    public static byte[] umaPagina(List<String> linhas) {
        return documento(linhas.size() > LINHAS_POR_PAGINA ? linhas.subList(0, LINHAS_POR_PAGINA) : linhas);
    }

    /** Uma página a cada {@value #LINHAS_POR_PAGINA} linhas. */
    public static byte[] documento(List<String> linhas) {
        List<List<String>> paginas = new ArrayList<>();
        for (int i = 0; i < Math.max(1, linhas.size()); i += LINHAS_POR_PAGINA) {
            paginas.add(linhas.subList(Math.min(i, linhas.size()), Math.min(i + LINHAS_POR_PAGINA, linhas.size())));
        }
        // Objetos: 1 catálogo, 2 páginas, 3 fonte; depois, para cada página, a página e o conteúdo.
        List<String> objetos = new ArrayList<>();
        objetos.add("<< /Type /Catalog /Pages 2 0 R >>");
        StringBuilder filhos = new StringBuilder();
        for (int p = 0; p < paginas.size(); p++) {
            filhos.append(4 + 2 * p).append(" 0 R ");
        }
        objetos.add("<< /Type /Pages /Kids [" + filhos.toString().strip() + "] /Count " + paginas.size() + " >>");
        objetos.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>");
        for (int p = 0; p < paginas.size(); p++) {
            objetos.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents " + (5 + 2 * p)
                    + " 0 R /Resources << /Font << /F1 3 0 R >> >> >>");
            String fluxo = conteudo(paginas.get(p));
            objetos.add("<< /Length " + fluxo.getBytes(StandardCharsets.ISO_8859_1).length + " >>\nstream\n" + fluxo
                    + "\nendstream");
        }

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

    private static String conteudo(List<String> linhas) {
        StringBuilder conteudo = new StringBuilder("BT /F1 9 Tf 40 800 Td 12 TL\n");
        for (String linha : linhas) {
            conteudo.append('(').append(escapar(linha)).append(") '\n");
        }
        return conteudo.append("ET").toString();
    }

    private static String escapar(String texto) {
        // Só Latin-1 (WinAnsi): caracteres fora dele viram "?".
        StringBuilder limpo = new StringBuilder();
        for (char c : texto.toCharArray()) {
            limpo.append(c == '—' ? '-' : c > 0xFF ? '?' : c);
        }
        return limpo.toString().replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private static void escrever(ByteArrayOutputStream saida, String texto) {
        saida.writeBytes(texto.getBytes(StandardCharsets.ISO_8859_1));
    }
}
