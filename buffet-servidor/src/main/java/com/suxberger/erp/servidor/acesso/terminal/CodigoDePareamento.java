package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Código de uso único e curta validade que registra um terminal novo ou substitui a máquina de um existente. */
@Entity
@Table(name = "acesso_codigo_pareamento")
class CodigoDePareamento extends EntidadeBase {

    @Column(nullable = false, unique = true)
    private String codigo;

    private UUID criadoPorOperadorId;

    private String nomeTerminal;

    private UUID terminalId;

    @Column(nullable = false)
    private Instant expiraEm;

    private Instant usadoEm;

    protected CodigoDePareamento() {}

    CodigoDePareamento(
            String codigo,
            Optional<UUID> criadoPorOperadorId,
            String nomeTerminal,
            Optional<UUID> terminalId,
            Instant expiraEm) {
        this.codigo = codigo;
        this.criadoPorOperadorId = criadoPorOperadorId.orElse(null);
        this.nomeTerminal = nomeTerminal;
        this.terminalId = terminalId.orElse(null);
        this.expiraEm = expiraEm;
    }

    boolean utilizavel(Instant agora) {
        return usadoEm == null && agora.isBefore(expiraEm);
    }

    void usar(Instant agora, UUID terminal) {
        this.usadoEm = agora;
        this.terminalId = terminal;
    }

    String getCodigo() {
        return codigo;
    }

    String getNomeTerminal() {
        return nomeTerminal;
    }

    Optional<UUID> terminalASubstituir() {
        return Optional.ofNullable(terminalId);
    }

    Instant getExpiraEm() {
        return expiraEm;
    }
}
