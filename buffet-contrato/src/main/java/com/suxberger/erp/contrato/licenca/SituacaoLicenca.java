package com.suxberger.erp.contrato.licenca;

import java.time.LocalDate;

/**
 * Situação da licença do restaurante, para os terminais avisarem ou bloquearem.
 *
 * @param validaAte último dia de uso normal (nulo sem licença)
 * @param bloqueiaEm primeiro dia bloqueado, depois da carência (nulo sem licença)
 * @param mensagem pronta para o operador (vazia com a licença em dia)
 */
public record SituacaoLicenca(
        Estado estado, String restaurante, int terminais, LocalDate validaAte, LocalDate bloqueiaEm, String mensagem) {

    public enum Estado {
        /** Desenvolvimento e testes: licença não exigida. */
        NAO_EXIGIDA,
        /** Nenhuma licença instalada: bloqueado. */
        SEM_LICENCA,
        VALIDA,
        VENCENDO,
        EM_CARENCIA,
        VENCIDA
    }

    public boolean bloqueada() {
        return estado == Estado.SEM_LICENCA || estado == Estado.VENCIDA;
    }

    public boolean avisar() {
        return estado == Estado.VENCENDO || estado == Estado.EM_CARENCIA;
    }
}
