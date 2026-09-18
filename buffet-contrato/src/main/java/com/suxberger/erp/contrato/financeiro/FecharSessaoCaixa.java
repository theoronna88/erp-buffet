package com.suxberger.erp.contrato.financeiro;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Contagem do operador por forma de pagamento; formas não informadas contam como zero. */
public record FecharSessaoCaixa(@NotNull List<@Valid ValorPorForma> contado) {}
