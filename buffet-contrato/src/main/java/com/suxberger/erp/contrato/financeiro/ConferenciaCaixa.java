package com.suxberger.erp.contrato.financeiro;

import com.suxberger.erp.contrato.vendas.FormaPagamento;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Esperado × contado por forma de pagamento (seção 4.3 do plano). O caixa só bate se <b>cada</b> forma bater: uma
 * sobra em dinheiro não compensa uma falta no cartão.
 *
 * @param divergente alguma forma com diferença
 * @param justificativa do operador, quando não bateu
 * @param decisao do gerente, depois de aprovado ou corrigido
 * @param parecer do gerente
 */
public record ConferenciaCaixa(
        UUID sessaoId,
        StatusSessaoCaixa status,
        Instant abertaEm,
        Instant fechadaEm,
        BigDecimal fundoTroco,
        int comandasFechadas,
        List<Linha> linhas,
        boolean divergente,
        BigDecimal diferencaTotal,
        String justificativa,
        DecisaoFechamentoCaixa decisao,
        String parecer) {

    /**
     * @param diferenca contado − esperado (negativo: falta)
     * @param contadoPeloOperador o que o operador contou; difere de {@code contado} quando o gerente corrigiu
     */
    public record Linha(
            FormaPagamento forma,
            BigDecimal esperado,
            BigDecimal contado,
            BigDecimal diferenca,
            BigDecimal contadoPeloOperador) {

        public boolean bate() {
            return diferenca.signum() == 0;
        }
    }
}
