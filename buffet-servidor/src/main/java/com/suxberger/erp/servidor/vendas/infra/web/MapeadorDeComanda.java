package com.suxberger.erp.servidor.vendas.infra.web;

import com.suxberger.erp.contrato.vendas.ComandaResumo;
import com.suxberger.erp.servidor.vendas.dominio.Comanda;
import com.suxberger.erp.servidor.vendas.dominio.Dinheiro;
import com.suxberger.erp.servidor.vendas.dominio.ItemComanda;
import com.suxberger.erp.servidor.vendas.dominio.Peso;

/** Domínio → DTOs do contrato. */
final class MapeadorDeComanda {

    private MapeadorDeComanda() {}

    static com.suxberger.erp.contrato.vendas.Comanda paraDto(Comanda comanda) {
        return new com.suxberger.erp.contrato.vendas.Comanda(
                comanda.getId(),
                comanda.getNumero(),
                comanda.getStatus(),
                comanda.getAbertaEm(),
                comanda.getItens().stream().map(MapeadorDeComanda::paraDto).toList(),
                comanda.subtotal().valor(),
                comanda.getDesconto().valor(),
                comanda.total().valor(),
                comanda.getVersao() == null ? 0 : comanda.getVersao());
    }

    static ComandaResumo resumo(Comanda comanda) {
        return new ComandaResumo(
                comanda.getId(),
                comanda.getNumero(),
                comanda.getAbertaEm(),
                (int) comanda.getItens().stream().filter(i -> !i.isCancelado()).count(),
                comanda.total().valor());
    }

    private static com.suxberger.erp.contrato.vendas.ItemComanda paraDto(ItemComanda item) {
        return new com.suxberger.erp.contrato.vendas.ItemComanda(
                item.getId(),
                item.getTipo(),
                item.getProdutoId(),
                item.getDescricao(),
                item.getPeso().map(Peso::gramas).orElse(null),
                item.getPrecoKg().map(Dinheiro::valor).orElse(null),
                item.getQuantidade().orElse(null),
                item.getPrecoUnitario().map(Dinheiro::valor).orElse(null),
                item.getValorTotal().valor(),
                item.getLancadoEm(),
                item.getTerminalId(),
                item.isCancelado(),
                item.getMotivoCancelamento().orElse(null));
    }
}
