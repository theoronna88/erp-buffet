package com.suxberger.erp.servidor.fiscal;

import java.util.UUID;

/**
 * Porta de emissão fiscal (seção 13.2 do plano). Até a fase fiscal existe só a implementação desativada; a real
 * (NFC-e/NF-e pela SVRS) entra atrás desta mesma interface, escolhida por {@code buffet.fiscal.emissor}.
 */
public interface EmissorFiscal {

    ResultadoEmissao emitir(SolicitacaoEmissao solicitacao);

    ResultadoCancelamento cancelar(UUID documentoFiscalId, String motivo);
}
