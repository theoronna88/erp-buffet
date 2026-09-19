package com.suxberger.erp.servidor.acesso;

import com.suxberger.erp.contrato.licenca.SituacaoLicenca;

/** Licença do restaurante, para os outros pontos do sistema. */
public interface LicencaApi {

    SituacaoLicenca situacao();

    /** Terminais ativos permitidos (0 = sem limite). */
    int maximoTerminais();
}
