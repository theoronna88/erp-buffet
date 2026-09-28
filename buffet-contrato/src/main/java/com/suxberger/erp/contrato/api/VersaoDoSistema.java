package com.suxberger.erp.contrato.api;

/**
 * Versão do servidor e se há instalador do terminal para atualizar. Terminal e servidor são compatíveis com a mesma
 * versão principal e secundária ({@code 1.0.x} com {@code 1.0.y}); a versão de desenvolvimento é sempre aceita. Mesmo
 * compatível, o terminal se atualiza quando o servidor publica um instalador mais novo que ele.
 *
 * @param instaladorDoTerminal nome do instalador disponível no servidor (nulo se não houver)
 * @param versaoDoInstalador versão desse instalador (nula se não houver)
 */
public record VersaoDoSistema(String servidor, String instaladorDoTerminal, String versaoDoInstalador) {

    public static final String DESENVOLVIMENTO = "dev";

    public boolean aceita(String versaoDoTerminal) {
        if (versaoDoTerminal == null
                || versaoDoTerminal.isBlank()
                || versaoDoTerminal.equals(DESENVOLVIMENTO)
                || servidor == null
                || servidor.equals(DESENVOLVIMENTO)) {
            return true;
        }
        return linha(versaoDoTerminal).equals(linha(servidor));
    }

    /** O servidor tem um instalador do terminal mais novo que a versão deste terminal. */
    public boolean temAtualizacaoPara(String versaoDoTerminal) {
        if (versaoDoInstalador == null
                || versaoDoTerminal == null
                || versaoDoTerminal.isBlank()
                || versaoDoTerminal.equals(DESENVOLVIMENTO)) {
            return false;
        }
        return comparar(versaoDoInstalador, versaoDoTerminal) > 0;
    }

    /** Compara só os números ({@code 1.0.12} > {@code 1.0.9}); o sufixo ({@code -SNAPSHOT}) é ignorado. */
    static int comparar(String a, String b) {
        int[] x = numeros(a);
        int[] y = numeros(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int diferenca = Integer.compare(i < x.length ? x[i] : 0, i < y.length ? y[i] : 0);
            if (diferenca != 0) {
                return diferenca;
            }
        }
        return 0;
    }

    private static int[] numeros(String versao) {
        String semSufixo = versao.split("-", 2)[0];
        return java.util.Arrays.stream(semSufixo.split("\\."))
                .mapToInt(parte -> parte.matches("\\d+") ? Integer.parseInt(parte) : 0)
                .toArray();
    }

    /** {@code 1.0.3-SNAPSHOT} → {@code 1.0}. */
    static String linha(String versao) {
        String[] partes = versao.split("[.-]");
        return partes.length >= 2 ? partes[0] + "." + partes[1] : versao;
    }
}
