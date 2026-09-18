package com.suxberger.erp.contrato.hardware;

import java.util.UUID;

/**
 * Impressora cadastrada no servidor (decisão D19).
 *
 * @param ip {@code TERMICA_REDE} e {@code A4}
 * @param porta porta TCP; {@code TERMICA_REDE} (padrão 9100)
 * @param terminalId {@code TERMICA_SERIAL}: terminal onde está fisicamente ligada
 * @param portaSerial {@code TERMICA_SERIAL}: porta COM exposta pelo driver USB
 * @param baud {@code TERMICA_SERIAL}
 * @param colunas térmicas: caracteres por linha
 */
public record Impressora(
        UUID id,
        String nome,
        TipoImpressora tipo,
        boolean ativa,
        String ip,
        Integer porta,
        UUID terminalId,
        String portaSerial,
        Integer baud,
        int colunas,
        boolean cortarPapel,
        boolean temGaveta) {}
