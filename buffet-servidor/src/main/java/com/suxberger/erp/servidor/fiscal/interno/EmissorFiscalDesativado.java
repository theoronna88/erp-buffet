package com.suxberger.erp.servidor.fiscal.interno;

import com.suxberger.erp.servidor.fiscal.EmissorFiscal;
import com.suxberger.erp.servidor.fiscal.ResultadoCancelamento;
import com.suxberger.erp.servidor.fiscal.ResultadoEmissao;
import com.suxberger.erp.servidor.fiscal.SolicitacaoEmissao;
import com.suxberger.erp.servidor.fiscal.StatusDocumentoFiscal;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Emissor enquanto a fase fiscal não chega: não fala com a SEFAZ; o documento fica {@code NAO_EMITIDO}. Assim o
 * fluxo completo (fechamento → evento → fiscal) já é exercitado.
 */
@Component
@ConditionalOnProperty(name = "buffet.fiscal.emissor", havingValue = "desativado", matchIfMissing = true)
class EmissorFiscalDesativado implements EmissorFiscal {

    @Override
    public ResultadoEmissao emitir(SolicitacaoEmissao solicitacao) {
        return new ResultadoEmissao(
                solicitacao.documentoFiscalId(), StatusDocumentoFiscal.NAO_EMITIDO, "Emissor fiscal desativado.");
    }

    @Override
    public ResultadoCancelamento cancelar(UUID documentoFiscalId, String motivo) {
        return new ResultadoCancelamento(
                documentoFiscalId, StatusDocumentoFiscal.NAO_EMITIDO, "Emissor fiscal desativado.");
    }
}
