package com.suxberger.erp.terminal.impressao;

import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ItemComanda;
import com.suxberger.erp.hardware.impressao.DocumentoImpressao;
import com.suxberger.erp.terminal.ui.Formatos;
import java.time.Instant;

/** Layouts dos documentos não fiscais (seção 12.2 do plano): todos com "NÃO É DOCUMENTO FISCAL" em destaque. */
public final class Layouts {

    public static final String NAO_FISCAL = "NÃO É DOCUMENTO FISCAL";

    private Layouts() {}

    /** Ticket de pesagem: número da comanda, peso, preço/kg, valor e hora. */
    public static DocumentoImpressao ticketDePesagem(Comanda comanda, ItemComanda item, String terminal) {
        return DocumentoImpressao.novo("Pesagem comanda " + comanda.numero())
                .destaque(NAO_FISCAL)
                .separador()
                .destaque("COMANDA " + comanda.numero())
                .linhaEmBranco()
                .colunas(item.descricao(), "")
                .colunas("Peso", Formatos.peso(item.pesoGramas()))
                .colunas("Preço/kg", Formatos.dinheiro(item.precoKg()))
                .colunasNegrito("Valor", Formatos.dinheiro(item.valorTotal()))
                .separador()
                .colunas("Total da comanda", Formatos.dinheiro(comanda.total()))
                .texto(Formatos.dataHora(item.lancadoEm() == null ? Instant.now() : item.lancadoEm()) + " — "
                        + terminal)
                .destaque(NAO_FISCAL)
                .corte()
                .construir();
    }
}
