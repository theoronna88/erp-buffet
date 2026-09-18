package com.suxberger.erp.contrato.financeiro;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Contagem do operador por forma de pagamento (formas não informadas contam como zero).
 *
 * @param justificativa obrigatória se alguma forma não bater: o que aconteceu, nas palavras do operador
 */
public record FecharSessaoCaixa(
        @NotNull List<@Valid ValorPorForma> contado,
        @Size(max = 1000) String justificativa) {}
