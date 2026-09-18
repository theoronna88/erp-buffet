package com.suxberger.erp.contrato.hardware;

import java.util.UUID;

/**
 * Impressora cadastrada usada pelo terminal em cada finalidade (decisão D19). {@code null}: não imprime.
 *
 * @param comprovante térmica para comprovantes e conferência de comanda
 * @param ticketPesagem térmica para o ticket de pesagem
 * @param documentoA4 impressora A4 para relatórios e DANFE
 */
public record ConfiguracaoImpressao(UUID comprovante, UUID ticketPesagem, UUID documentoA4) {

    public static ConfiguracaoImpressao nenhuma() {
        return new ConfiguracaoImpressao(null, null, null);
    }
}
