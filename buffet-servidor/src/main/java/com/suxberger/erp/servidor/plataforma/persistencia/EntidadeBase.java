package com.suxberger.erp.servidor.plataforma.persistencia;

import com.suxberger.erp.servidor.plataforma.Uuids;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Colunas comuns a toda tabela (seção 9.1 do plano): chave {@code UUID} v7 gerada na aplicação, {@code versao} para
 * bloqueio otimista e {@code criado_em}/{@code atualizado_em}. Com a versão ainda nula, o Spring Data sabe que a
 * entidade é nova e faz {@code persist} em vez de {@code merge}.
 */
@MappedSuperclass
public abstract class EntidadeBase {

    @Id
    private UUID id;

    @Version
    private Long versao;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant atualizadoEm;

    protected EntidadeBase() {
        this.id = Uuids.novo();
    }

    public UUID getId() {
        return id;
    }

    public Long getVersao() {
        return versao;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    @Override
    public boolean equals(Object outro) {
        return this == outro
                || (outro instanceof EntidadeBase entidade
                        && getClass() == entidade.getClass()
                        && id.equals(entidade.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
