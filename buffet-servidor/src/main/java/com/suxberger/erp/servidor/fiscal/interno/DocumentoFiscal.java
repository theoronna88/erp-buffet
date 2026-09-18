package com.suxberger.erp.servidor.fiscal.interno;

import com.suxberger.erp.servidor.fiscal.StatusDocumentoFiscal;
import com.suxberger.erp.servidor.fiscal.TipoDocumentoFiscal;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "fiscal_documento")
class DocumentoFiscal extends EntidadeBase {

    @Column(nullable = false)
    private UUID comandaId;

    /** Qual fechamento da comanda (a reabertura desfaz um fechamento e o próximo tem outro documento). */
    @Column(nullable = false)
    private int fechamento;

    @Column(nullable = false)
    private int numeroComanda;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoDocumentoFiscal tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusDocumentoFiscal status;

    private String documentoConsumidor;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    private String mensagem;

    protected DocumentoFiscal() {}

    DocumentoFiscal(
            UUID comandaId, int numeroComanda, TipoDocumentoFiscal tipo, String documentoConsumidor, BigDecimal total) {
        this.comandaId = comandaId;
        this.numeroComanda = numeroComanda;
        this.tipo = tipo;
        this.documentoConsumidor = documentoConsumidor;
        this.total = total;
        this.status = StatusDocumentoFiscal.PENDENTE;
    }

    void registrar(StatusDocumentoFiscal status, String mensagem) {
        this.status = status;
        this.mensagem = mensagem;
    }

    UUID getComandaId() {
        return comandaId;
    }

    int getNumeroComanda() {
        return numeroComanda;
    }

    TipoDocumentoFiscal getTipo() {
        return tipo;
    }

    StatusDocumentoFiscal getStatus() {
        return status;
    }

    String getDocumentoConsumidor() {
        return documentoConsumidor;
    }

    BigDecimal getTotal() {
        return total;
    }

    String getMensagem() {
        return mensagem;
    }
}
