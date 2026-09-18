package com.suxberger.erp.terminal.impressao;

import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ItemComanda;
import com.suxberger.erp.contrato.vendas.Pagamento;
import com.suxberger.erp.hardware.impressao.DocumentoImpressao;
import com.suxberger.erp.terminal.ui.Formatos;
import java.time.Instant;

/** Layouts dos documentos não fiscais (seção 12.2 do plano): todos com "NÃO É DOCUMENTO FISCAL" em destaque. */
public final class Layouts {

    public static final String NAO_FISCAL = "NÃO É DOCUMENTO FISCAL";

    private Layouts() {}

    /** Página de teste pedida pelo técnico: confirma que a impressora certa recebe e imprime. */
    public static DocumentoImpressao paginaDeTeste(String terminal, String usos) {
        return DocumentoImpressao.novo("Página de teste")
                .destaque("PÁGINA DE TESTE")
                .separador()
                .colunas("Terminal", terminal)
                .colunas("Usada para", usos)
                .texto(Formatos.dataHora(Instant.now()))
                .separador()
                .centro("Se você está lendo isto, a impressora funciona.")
                .destaque(NAO_FISCAL)
                .corte()
                .construir();
    }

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

    /** Conferência de comanda: itens e total parcial, para o cliente conferir antes de pagar. */
    public static DocumentoImpressao conferenciaDeComanda(Comanda comanda, String terminal) {
        DocumentoImpressao.Construtor documento = DocumentoImpressao.novo("Conferência comanda " + comanda.numero())
                .destaque(NAO_FISCAL)
                .destaque("CONFERÊNCIA — COMANDA " + comanda.numero())
                .separador();
        itens(documento, comanda);
        return documento
                .separador()
                .colunas("Subtotal", Formatos.dinheiro(comanda.subtotal()))
                .colunas("Desconto", Formatos.dinheiro(comanda.desconto()))
                .colunasNegrito("TOTAL", Formatos.dinheiro(comanda.total()))
                .texto(Formatos.dataHora(Instant.now()) + " — " + terminal)
                .destaque(NAO_FISCAL)
                .corte()
                .construir();
    }

    /** Comprovante de fechamento: itens, desconto, total, pagamentos, troco, operador e data/hora. */
    public static DocumentoImpressao comprovanteDeFechamento(Comanda comanda, String operador, String terminal) {
        DocumentoImpressao.Construtor documento = DocumentoImpressao.novo("Comprovante comanda " + comanda.numero())
                .destaque(NAO_FISCAL)
                .destaque("COMANDA " + comanda.numero())
                .separador();
        itens(documento, comanda);
        documento
                .separador()
                .colunas("Subtotal", Formatos.dinheiro(comanda.subtotal()))
                .colunas("Desconto", Formatos.dinheiro(comanda.desconto()))
                .colunasNegrito("TOTAL", Formatos.dinheiro(comanda.total()))
                .separador();
        for (Pagamento pagamento : comanda.pagamentos()) {
            documento.colunas(
                    forma(pagamento),
                    Formatos.dinheiro(
                            pagamento.valorRecebido() != null ? pagamento.valorRecebido() : pagamento.valor()));
        }
        if (comanda.troco().signum() > 0) {
            documento.colunasNegrito("Troco", Formatos.dinheiro(comanda.troco()));
        }
        if (comanda.documentoConsumidor() != null) {
            documento.texto("CPF/CNPJ: " + comanda.documentoConsumidor());
        }
        return documento
                .separador()
                .texto("Operador: " + operador)
                .texto(Formatos.dataHora(comanda.fechadaEm() == null ? Instant.now() : comanda.fechadaEm()) + " — "
                        + terminal)
                .destaque(NAO_FISCAL)
                .corte()
                .construir();
    }

    /** Relatório de fechamento de caixa: esperado × contado por forma e diferença. */
    public static DocumentoImpressao relatorioDeCaixa(ConferenciaCaixa conferencia, String operador, String terminal) {
        DocumentoImpressao.Construtor documento = DocumentoImpressao.novo("Fechamento de caixa")
                .destaque(NAO_FISCAL)
                .destaque("FECHAMENTO DE CAIXA")
                .texto("Terminal: " + terminal)
                .texto("Aberto em " + Formatos.dataHora(conferencia.abertaEm()))
                .texto("Fechado em " + Formatos.dataHora(conferencia.fechadaEm()))
                .colunas("Fundo de troco", Formatos.dinheiro(conferencia.fundoTroco()))
                .colunas("Comandas fechadas", String.valueOf(conferencia.comandasFechadas()))
                .separador();
        for (ConferenciaCaixa.Linha linha : conferencia.linhas()) {
            documento
                    .negrito(nomeDaForma(linha.forma()) + (linha.bate() ? "" : "  (NÃO BATEU)"))
                    .colunas("  Esperado", Formatos.dinheiro(linha.esperado()))
                    .colunas("  Contado", Formatos.dinheiro(linha.contado()))
                    .colunas("  Diferença", Formatos.dinheiro(linha.diferenca()));
            if (linha.contadoPeloOperador() != null
                    && linha.contadoPeloOperador().compareTo(linha.contado()) != 0) {
                documento.colunas("  Contado pelo operador", Formatos.dinheiro(linha.contadoPeloOperador()));
            }
        }
        documento.separador().colunasNegrito("DIFERENÇA TOTAL", Formatos.dinheiro(conferencia.diferencaTotal()));
        if (conferencia.justificativa() != null) {
            documento.linhaEmBranco().negrito("Justificativa do operador:").texto(conferencia.justificativa());
        }
        if (conferencia.decisao() != null) {
            documento
                    .linhaEmBranco()
                    .negrito(
                            switch (conferencia.decisao()) {
                                case APROVADO -> "APROVADO PELO GERENTE:";
                                case CORRIGIDO -> "CORRIGIDO PELO GERENTE:";
                            })
                    .texto(conferencia.parecer());
        }
        return documento
                .separador()
                .texto("Operador: " + operador)
                .destaque(NAO_FISCAL)
                .corte()
                .construir();
    }

    public static String nomeDaForma(com.suxberger.erp.contrato.vendas.FormaPagamento forma) {
        return switch (forma) {
            case DINHEIRO -> "Dinheiro";
            case CREDITO -> "Crédito";
            case DEBITO -> "Débito";
            case PIX -> "Pix";
            case VOUCHER -> "Voucher";
        };
    }

    private static void itens(DocumentoImpressao.Construtor documento, Comanda comanda) {
        for (ItemComanda item : comanda.itens()) {
            if (item.cancelado()) {
                continue;
            }
            String detalhe = item.pesoGramas() != null
                    ? Formatos.peso(item.pesoGramas()) + " × " + Formatos.dinheiro(item.precoKg()) + "/kg"
                    : item.quantidade() + " × " + Formatos.dinheiro(item.precoUnitario());
            documento.texto(item.descricao()).colunas("  " + detalhe, Formatos.dinheiro(item.valorTotal()));
        }
    }

    private static String forma(Pagamento pagamento) {
        return nomeDaForma(pagamento.forma());
    }
}
