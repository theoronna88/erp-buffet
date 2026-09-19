package com.suxberger.erp.terminal.licenca;

import com.suxberger.erp.contrato.licenca.SituacaoLicenca;
import java.util.Optional;

/** Licença do restaurante no servidor (bloqueante: fora da thread do JavaFX). */
public interface ServicoDeLicenca {

    SituacaoLicenca situacao();

    SituacaoLicenca instalar(String conteudo, Optional<String> autorizador);
}
