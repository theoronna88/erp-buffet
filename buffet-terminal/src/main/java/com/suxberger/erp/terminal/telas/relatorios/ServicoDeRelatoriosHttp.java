package com.suxberger.erp.terminal.telas.relatorios;

import com.suxberger.erp.contrato.relatorios.RelatorioDeProducao;
import com.suxberger.erp.contrato.relatorios.RelatorioDeVendas;
import com.suxberger.erp.terminal.api.ClienteApi;
import java.time.LocalDate;

public class ServicoDeRelatoriosHttp implements ServicoDeRelatorios {

    private final ClienteApi api;

    public ServicoDeRelatoriosHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public RelatorioDeVendas vendas(LocalDate de, LocalDate ate) {
        return api.get("/api/v1/relatorios/vendas?de=" + de + "&ate=" + ate, RelatorioDeVendas.class);
    }

    @Override
    public RelatorioDeProducao producao(LocalDate de, LocalDate ate) {
        return api.get("/api/v1/relatorios/producao?de=" + de + "&ate=" + ate, RelatorioDeProducao.class);
    }
}
