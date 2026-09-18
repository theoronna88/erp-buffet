package com.suxberger.erp.terminal.telas.estoque;

import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.estoque.MovimentoEstoque;
import com.suxberger.erp.contrato.estoque.RegistrarEntrada;
import com.suxberger.erp.contrato.estoque.RegistrarInventario;
import com.suxberger.erp.contrato.estoque.SalvarInsumo;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Estoque (bloqueante: fora da thread do JavaFX). */
public interface ServicoDeEstoque {

    List<Insumo> insumos();

    Insumo salvarInsumo(Optional<UUID> id, SalvarInsumo dados);

    Insumo entrada(RegistrarEntrada entrada, UUID chave);

    Insumo inventario(RegistrarInventario contagem, UUID chave);

    List<MovimentoEstoque> movimentos(UUID insumo);
}
