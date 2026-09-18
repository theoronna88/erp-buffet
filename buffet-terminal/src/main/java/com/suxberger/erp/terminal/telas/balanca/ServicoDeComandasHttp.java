package com.suxberger.erp.terminal.telas.balanca;

import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.LancarItem;
import com.suxberger.erp.contrato.vendas.LancarPesagem;
import com.suxberger.erp.terminal.api.ClienteApi;
import com.suxberger.erp.terminal.api.ErroApiException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.type.TypeReference;

public class ServicoDeComandasHttp implements ServicoDeComandas {

    private final ClienteApi api;

    public ServicoDeComandasHttp(ClienteApi api) {
        this.api = api;
    }

    @Override
    public Optional<Comanda> abertaComNumero(int numero) {
        try {
            return Optional.of(api.get("/api/v1/comandas/por-numero/" + numero, Comanda.class));
        } catch (ErroApiException e) {
            if (CodigoErro.COMANDA_NAO_ENCONTRADA.name().equals(e.codigo())) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public Comanda pesar(int numero, UUID produtoId, int gramas, UUID chave) {
        return api.post(
                "/api/v1/comandas/por-numero/" + numero + "/pesagens",
                new LancarPesagem(produtoId, gramas),
                Comanda.class,
                chave);
    }

    @Override
    public Comanda lancarItem(int numero, UUID produtoId, int quantidade, UUID chave) {
        return api.post(
                "/api/v1/comandas/por-numero/" + numero + "/itens",
                new LancarItem(produtoId, quantidade),
                Comanda.class,
                chave);
    }

    @Override
    public List<Produto> produtosAtivos() {
        return api.get("/api/v1/produtos?ativos=true", new TypeReference<List<Produto>>() {});
    }
}
