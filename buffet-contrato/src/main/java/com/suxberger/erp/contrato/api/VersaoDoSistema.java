package com.suxberger.erp.contrato.api;

/**
 * Versão do servidor e se há instalador do terminal para atualizar. Terminal e servidor são compatíveis com a mesma
 * versão principal e secundária ({@code 1.0.x} com {@code 1.0.y}); a versão de desenvolvimento é sempre aceita.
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

    /** {@code 1.0.3-SNAPSHOT} → {@code 1.0}. */
    static String linha(String versao) {
        String[] partes = versao.split("[.-]");
        return partes.length >= 2 ? partes[0] + "." + partes[1] : versao;
    }
}
