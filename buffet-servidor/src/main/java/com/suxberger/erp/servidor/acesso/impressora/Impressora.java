package com.suxberger.erp.servidor.acesso.impressora;

import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.contrato.hardware.TipoImpressora;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Optional;
import java.util.UUID;

/** Impressora cadastrada com nome (decisão D19): térmica de rede, térmica USB-serial ou A4. */
@Entity
@Table(name = "acesso_impressora")
public class Impressora extends EntidadeBase {

    static final int PORTA_PADRAO_REDE = 9100;
    static final int BAUD_PADRAO = 9600;

    @Column(nullable = false)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoImpressora tipo;

    @Column(nullable = false)
    private boolean ativa;

    private String ip;
    private Integer porta;
    private UUID terminalId;
    private String portaSerial;
    private Integer baud;

    @Column(nullable = false)
    private int colunas;

    @Column(nullable = false)
    private boolean cortarPapel;

    @Column(nullable = false)
    private boolean temGaveta;

    protected Impressora() {}

    Impressora(SalvarImpressora dados) {
        alterar(dados);
    }

    /** Guarda só os campos que valem para o tipo; os demais ficam vazios. */
    void alterar(SalvarImpressora dados) {
        this.nome = dados.nome().strip();
        this.tipo = dados.tipo();
        this.ativa = dados.ativa();
        this.colunas = dados.colunas();
        this.ip = null;
        this.porta = null;
        this.terminalId = null;
        this.portaSerial = null;
        this.baud = null;
        switch (dados.tipo()) {
            case TERMICA_REDE -> {
                this.ip = dados.ip().strip();
                this.porta = Optional.ofNullable(dados.porta()).orElse(PORTA_PADRAO_REDE);
            }
            case TERMICA_SERIAL -> {
                this.terminalId = dados.terminalId();
                this.portaSerial = dados.portaSerial().strip();
                this.baud = Optional.ofNullable(dados.baud()).orElse(BAUD_PADRAO);
            }
            case A4 -> this.ip = dados.ip().strip();
        }
        this.cortarPapel = tipo.termica() && dados.cortarPapel();
        this.temGaveta = tipo.termica() && dados.temGaveta();
    }

    /** Pode ser usada pelo terminal: as de rede por qualquer um; a USB-serial só pelo PC onde está ligada. */
    public boolean utilizavelPor(UUID terminal) {
        return ativa && (tipo != TipoImpressora.TERMICA_SERIAL || terminal.equals(terminalId));
    }

    public String getNome() {
        return nome;
    }

    public TipoImpressora getTipo() {
        return tipo;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public boolean isTemGaveta() {
        return temGaveta;
    }

    public UUID getTerminalId() {
        return terminalId;
    }

    public com.suxberger.erp.contrato.hardware.Impressora paraDto() {
        return new com.suxberger.erp.contrato.hardware.Impressora(
                getId(), nome, tipo, ativa, ip, porta, terminalId, portaSerial, baud, colunas, cortarPapel, temGaveta);
    }
}
