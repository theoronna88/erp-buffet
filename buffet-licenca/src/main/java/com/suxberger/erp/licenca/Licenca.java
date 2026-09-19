package com.suxberger.erp.licenca;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Licença de um restaurante, emitida e assinada pela empresa.
 *
 * @param terminais terminais ativos permitidos (a mensalidade é por terminal; 0 = sem limite)
 * @param validaAte último dia de uso normal
 * @param carenciaDias dias depois do vencimento em que o sistema ainda funciona, com aviso
 */
public record Licenca(
        UUID id, String restaurante, int terminais, LocalDate validaAte, int carenciaDias, LocalDate emitidaEm) {

    /** Dias antes do vencimento em que a gerência começa a ser avisada. */
    public static final int DIAS_DE_AVISO = 7;

    public Licenca {
        if (restaurante == null || restaurante.isBlank()) {
            throw new IllegalArgumentException("A licença precisa do nome do restaurante.");
        }
        if (terminais < 0 || carenciaDias < 0) {
            throw new IllegalArgumentException("Terminais e carência não podem ser negativos.");
        }
    }

    /** Primeiro dia bloqueado: depois do vencimento e da carência. */
    public LocalDate bloqueadaEm() {
        return validaAte.plusDays(carenciaDias + 1L);
    }

    public Situacao situacao(LocalDate hoje) {
        if (!hoje.isBefore(bloqueadaEm())) {
            return Situacao.VENCIDA;
        }
        if (hoje.isAfter(validaAte)) {
            return Situacao.EM_CARENCIA;
        }
        if (!hoje.isBefore(validaAte.minusDays(DIAS_DE_AVISO - 1L))) {
            return Situacao.VENCENDO;
        }
        return Situacao.VALIDA;
    }

    public enum Situacao {
        VALIDA,
        /** Faltam {@value #DIAS_DE_AVISO} dias ou menos: avisar a gerência. */
        VENCENDO,
        /** Venceu, ainda funciona com aviso em todos os terminais. */
        EM_CARENCIA,
        /** Bloqueada: nenhum terminal opera até instalar uma licença renovada. */
        VENCIDA
    }
}
