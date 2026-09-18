package com.suxberger.erp.terminal.telas.aprovacoes;

import com.suxberger.erp.contrato.financeiro.AprovarFechamentoCaixa;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.FechamentoAguardando;
import com.suxberger.erp.terminal.api.ClienteApi;
import java.util.List;
import java.util.UUID;
import tools.jackson.core.type.TypeReference;

public class ServicoDeAprovacoesHttp implements ServicoDeAprovacoes {

    private final ClienteApi api;

    public ServicoDeAprovacoesHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public List<FechamentoAguardando> aguardando() {
        return api.get(
                "/api/v1/caixa/sessoes/aguardando-aprovacao", new TypeReference<List<FechamentoAguardando>>() {});
    }

    @Override
    public ConferenciaCaixa decidir(UUID sessao, AprovarFechamentoCaixa decisao) {
        return api.post("/api/v1/caixa/sessoes/" + sessao + "/aprovacao", decisao, ConferenciaCaixa.class);
    }
}
