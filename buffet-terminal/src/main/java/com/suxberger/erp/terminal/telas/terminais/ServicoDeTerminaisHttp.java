package com.suxberger.erp.terminal.telas.terminais;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.CodigoPareamento;
import com.suxberger.erp.contrato.acesso.GerarCodigoPareamento;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.terminal.api.ClienteApi;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.type.TypeReference;

public class ServicoDeTerminaisHttp implements ServicoDeTerminais {

    private final ClienteApi api;

    public ServicoDeTerminaisHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public List<Terminal> terminais() {
        return api.get("/api/v1/terminais", new TypeReference<List<Terminal>>() {});
    }

    @Override
    public CodigoPareamento gerarCodigo(String nomeTerminal, Optional<UUID> substituir) {
        return api.post(
                "/api/v1/pareamentos",
                new GerarCodigoPareamento(nomeTerminal, substituir.orElse(null)),
                CodigoPareamento.class);
    }

    @Override
    public void revogar(UUID terminalId) {
        api.delete("/api/v1/terminais/" + terminalId);
    }

    @Override
    public Terminal alterar(UUID terminalId, AlterarTerminal alteracao) {
        return api.put("/api/v1/terminais/" + terminalId + "/configuracao", alteracao, Terminal.class);
    }

    @Override
    public List<Impressora> impressoras(Optional<UUID> utilizaveisPor) {
        String filtro = utilizaveisPor.map(id -> "?utilizaveisPor=" + id).orElse("");
        return api.get("/api/v1/impressoras" + filtro, new TypeReference<List<Impressora>>() {});
    }

    @Override
    public Impressora salvarImpressora(Optional<UUID> id, SalvarImpressora dados) {
        return id.map(i -> api.put("/api/v1/impressoras/" + i, dados, Impressora.class))
                .orElseGet(() -> api.post("/api/v1/impressoras", dados, Impressora.class));
    }

    @Override
    public void excluirImpressora(UUID id) {
        api.delete("/api/v1/impressoras/" + id);
    }
}
