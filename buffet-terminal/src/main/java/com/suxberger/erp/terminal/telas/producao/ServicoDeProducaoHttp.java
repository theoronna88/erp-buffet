package com.suxberger.erp.terminal.telas.producao;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.producao.LancamentoProducao;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.ProducaoDoDia;
import com.suxberger.erp.contrato.producao.RegistrarProducao;
import com.suxberger.erp.contrato.producao.RegistrarSobra;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.contrato.producao.Sobra;
import com.suxberger.erp.contrato.vendas.Cancelamento;
import com.suxberger.erp.terminal.api.ClienteApi;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.type.TypeReference;

public class ServicoDeProducaoHttp implements ServicoDeProducao {

    private final ClienteApi api;

    public ServicoDeProducaoHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public List<Preparacao> preparacoes() {
        return api.get("/api/v1/producao/preparacoes", new TypeReference<List<Preparacao>>() {});
    }

    @Override
    public Preparacao salvarPreparacao(Optional<UUID> id, SalvarPreparacao dados) {
        return id.map(i -> api.put("/api/v1/producao/preparacoes/" + i, dados, Preparacao.class))
                .orElseGet(() -> api.post("/api/v1/producao/preparacoes", dados, Preparacao.class));
    }

    @Override
    public List<Insumo> insumos() {
        return api.get("/api/v1/estoque/insumos", new TypeReference<List<Insumo>>() {});
    }

    @Override
    public ProducaoDoDia dia(LocalDate data) {
        return api.get("/api/v1/producao/dia?data=" + data, ProducaoDoDia.class);
    }

    @Override
    public LancamentoProducao produzir(RegistrarProducao pedido, UUID chave) {
        return api.post("/api/v1/producao/lancamentos", pedido, LancamentoProducao.class, chave);
    }

    @Override
    public LancamentoProducao cancelar(UUID lancamento, String motivo, Optional<String> autorizador) {
        return api.post(
                "/api/v1/producao/lancamentos/" + lancamento + "/cancelamento",
                new Cancelamento(motivo),
                LancamentoProducao.class,
                Optional.empty(),
                autorizador.map(pin -> Map.of(Cabecalhos.AUTORIZADOR_PIN, pin)).orElse(Map.of()));
    }

    @Override
    public Sobra sobra(RegistrarSobra pedido, UUID chave) {
        return api.post("/api/v1/producao/sobras", pedido, Sobra.class, chave);
    }

    @Override
    public void excluirSobra(UUID sobra) {
        api.delete("/api/v1/producao/sobras/" + sobra);
    }
}
