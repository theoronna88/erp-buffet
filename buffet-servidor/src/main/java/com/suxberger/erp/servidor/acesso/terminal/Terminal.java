package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.HardwareDetectado;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Computador com o aplicativo pareado. É caracterizado só pelo hardware que possui (decisão D16); o que cada
 * operador vê depende do login (D15).
 */
@Entity
@Table(name = "acesso_terminal")
public class Terminal extends EntidadeBase {

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private String chaveHash;

    @Column(nullable = false)
    private boolean ativo;

    private Instant ultimoContatoEm;

    private String versaoApp;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TelaInicial telaInicial;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private ConfiguracaoHardware configuracaoHardware;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private HardwareDetectado hardwareDetectado;

    protected Terminal() {}

    Terminal(String nome, String chaveHash, String versaoApp) {
        this.nome = nome.strip();
        this.chaveHash = chaveHash;
        this.versaoApp = versaoApp;
        this.ativo = true;
        this.telaInicial = TelaInicial.MENU;
        this.configuracaoHardware = ConfiguracaoHardware.padrao();
        this.hardwareDetectado = HardwareDetectado.vazio();
    }

    /** "Substituir máquina": o PC novo assume este terminal, com nome e configuração; só a chave muda. */
    void substituirMaquina(String novaChaveHash, String versaoApp) {
        this.chaveHash = novaChaveHash;
        this.versaoApp = versaoApp;
        this.ativo = true;
    }

    void revogar() {
        this.ativo = false;
    }

    void alterar(String nome, TelaInicial telaInicial, ConfiguracaoHardware configuracao) {
        this.nome = nome.strip();
        this.telaInicial = telaInicial;
        this.configuracaoHardware = configuracao;
    }

    void informarHardwareDetectado(HardwareDetectado detectado) {
        this.hardwareDetectado = detectado;
    }

    void registrarContato(Instant quando, Optional<String> versaoApp) {
        this.ultimoContatoEm = quando;
        versaoApp.ifPresent(v -> this.versaoApp = v);
    }

    public String getNome() {
        return nome;
    }

    public String getChaveHash() {
        return chaveHash;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Instant getUltimoContatoEm() {
        return ultimoContatoEm;
    }

    public String getVersaoApp() {
        return versaoApp;
    }

    public TelaInicial getTelaInicial() {
        return telaInicial;
    }

    public ConfiguracaoHardware getConfiguracaoHardware() {
        return configuracaoHardware;
    }

    public HardwareDetectado getHardwareDetectado() {
        return hardwareDetectado;
    }
}
