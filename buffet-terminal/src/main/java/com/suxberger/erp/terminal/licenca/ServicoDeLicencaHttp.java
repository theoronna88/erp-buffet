package com.suxberger.erp.terminal.licenca;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.licenca.InstalarLicenca;
import com.suxberger.erp.contrato.licenca.SituacaoLicenca;
import com.suxberger.erp.terminal.api.ClienteApi;
import java.util.Map;
import java.util.Optional;

public class ServicoDeLicencaHttp implements ServicoDeLicenca {

    private final ClienteApi api;

    public ServicoDeLicencaHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public SituacaoLicenca situacao() {
        return api.get("/api/v1/licenca", SituacaoLicenca.class);
    }

    @Override
    public SituacaoLicenca instalar(String conteudo, Optional<String> autorizador) {
        return api.post(
                "/api/v1/licenca",
                new InstalarLicenca(conteudo),
                SituacaoLicenca.class,
                Optional.empty(),
                autorizador.map(pin -> Map.of(Cabecalhos.AUTORIZADOR_PIN, pin)).orElse(Map.of()));
    }
}
