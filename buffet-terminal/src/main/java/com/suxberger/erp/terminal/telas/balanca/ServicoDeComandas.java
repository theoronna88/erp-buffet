package com.suxberger.erp.terminal.telas.balanca;

import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.vendas.Comanda;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Comandas na balança (e no caixa). Bloqueante: chame fora da thread do JavaFX. */
public interface ServicoDeComandas {

    /** A comanda aberta com o número, se houver. */
    Optional<Comanda> abertaComNumero(int numero);

    Comanda pesar(int numero, UUID produtoId, int gramas, UUID chaveIdempotencia);

    Comanda lancarItem(int numero, UUID produtoId, int quantidade, UUID chaveIdempotencia);

    List<Produto> produtosAtivos();
}
