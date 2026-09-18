package com.suxberger.erp.servidor.fiscal.interno;

import com.suxberger.erp.servidor.fiscal.EmissorFiscal;
import com.suxberger.erp.servidor.fiscal.ResultadoEmissao;
import com.suxberger.erp.servidor.fiscal.SolicitacaoEmissao;
import com.suxberger.erp.servidor.fiscal.StatusDocumentoFiscal;
import com.suxberger.erp.servidor.fiscal.TipoDocumentoFiscal;
import com.suxberger.erp.servidor.plataforma.Uuids;
import com.suxberger.erp.servidor.vendas.ComandaFechada;
import com.suxberger.erp.servidor.vendas.ComandaReaberta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Pede a emissão quando a comanda fecha. Roda depois do commit da venda, em transação própria: uma falha fiscal
 * nunca desfaz a venda, só deixa o documento pendente (seção 13.2 do plano). Idempotente: um documento por comanda.
 */
@Component
class EmissaoNoFechamento {

    private static final Logger log = LoggerFactory.getLogger(EmissaoNoFechamento.class);

    private final DocumentoFiscalRepository documentos;
    private final EmissorFiscal emissor;

    EmissaoNoFechamento(DocumentoFiscalRepository documentos, EmissorFiscal emissor) {
        this.documentos = documentos;
        this.emissor = emissor;
    }

    @ApplicationModuleListener
    void comandaFechada(ComandaFechada evento) {
        TipoDocumentoFiscal tipo =
                evento.tipoDocumentoFiscal() == com.suxberger.erp.contrato.vendas.TipoDocumentoFiscal.NOTA_GRANDE
                        ? TipoDocumentoFiscal.NOTA_NFE
                        : TipoDocumentoFiscal.CUPOM_NFCE;
        int criados = documentos.criarPendente(
                Uuids.novo(),
                evento.comandaId(),
                evento.fechamento(),
                evento.numero(),
                tipo.name(),
                evento.documentoConsumidor(),
                evento.total());
        if (criados == 0) {
            return; // evento reenviado, ou fechamento já desfeito pela reabertura: o documento já existe
        }
        DocumentoFiscal documento = documentos
                .findByComandaIdAndFechamento(evento.comandaId(), evento.fechamento())
                .orElseThrow();
        try {
            ResultadoEmissao resultado = emissor.emitir(new SolicitacaoEmissao(
                    documento.getId(),
                    evento.comandaId(),
                    evento.numero(),
                    tipo,
                    evento.documentoConsumidor(),
                    evento.total(),
                    evento.fechadaEm()));
            documento.registrar(resultado.status(), resultado.mensagem());
        } catch (RuntimeException e) {
            log.error("Falha na emissão fiscal da comanda {}; fica pendente", evento.numero(), e);
            documento.registrar(StatusDocumentoFiscal.PENDENTE, "Falha na emissão: " + e.getMessage());
        }
    }

    /**
     * Reabertura (invariante 8): cancela o documento do fechamento desfeito. Se a reabertura chegar antes do
     * fechamento, cria o documento já cancelado e o fechamento não emite nada. <b>Com documento autorizado, o
     * cancelamento na SEFAZ é da Fase 7.</b>
     */
    @ApplicationModuleListener
    void comandaReaberta(ComandaReaberta evento) {
        documentos.criarPendente(
                Uuids.novo(),
                evento.comandaId(),
                evento.fechamento(),
                evento.numero(),
                TipoDocumentoFiscal.CUPOM_NFCE.name(),
                null,
                evento.total());
        DocumentoFiscal documento = documentos
                .findByComandaIdAndFechamento(evento.comandaId(), evento.fechamento())
                .orElseThrow();
        documento.registrar(StatusDocumentoFiscal.CANCELADO, "Comanda reaberta: " + evento.motivo());
    }
}
