package com.suxberger.erp.servidor.acesso.sessao;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RepositorioDeSessoes {

    private final JdbcClient jdbc;

    RepositorioDeSessoes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Abre a sessão do terminal, substituindo a anterior (troca de operador). */
    void abrir(SessaoAberta sessao, Instant agora) {
        jdbc.sql("DELETE FROM acesso_sessao_operador WHERE terminal_id = :terminal")
                .param("terminal", sessao.terminalId())
                .update();
        jdbc.sql("""
                        INSERT INTO acesso_sessao_operador
                            (token_hash, operador_id, terminal_id, criado_em, atualizado_em, expira_em)
                        VALUES (:token, :operador, :terminal, :agora, :agora, :expira)
                        """)
                .param("token", sessao.tokenHash())
                .param("operador", sessao.operadorId())
                .param("terminal", sessao.terminalId())
                .param("agora", Timestamp.from(agora))
                .param("expira", Timestamp.from(sessao.expiraEm()))
                .update();
    }

    Optional<SessaoAberta> buscar(String tokenHash, UUID terminalId, Instant agora) {
        return jdbc.sql("""
                        SELECT token_hash, operador_id, terminal_id, expira_em FROM acesso_sessao_operador
                         WHERE token_hash = :token AND terminal_id = :terminal AND expira_em > :agora
                        """)
                .param("token", tokenHash)
                .param("terminal", terminalId)
                .param("agora", Timestamp.from(agora))
                .query((rs, n) -> new SessaoAberta(
                        rs.getString("token_hash"),
                        rs.getObject("operador_id", UUID.class),
                        rs.getObject("terminal_id", UUID.class),
                        rs.getTimestamp("expira_em").toInstant()))
                .optional();
    }

    void renovar(String tokenHash, Instant agora, Instant expiraEm) {
        jdbc.sql("""
                        UPDATE acesso_sessao_operador SET expira_em = :expira, atualizado_em = :agora
                         WHERE token_hash = :token
                        """)
                .param("expira", Timestamp.from(expiraEm))
                .param("agora", Timestamp.from(agora))
                .param("token", tokenHash)
                .update();
    }

    void encerrarDoTerminal(UUID terminalId) {
        jdbc.sql("DELETE FROM acesso_sessao_operador WHERE terminal_id = :terminal")
                .param("terminal", terminalId)
                .update();
    }

    /** Encerra as sessões do operador e devolve os terminais onde ele estava logado. */
    List<UUID> encerrarDoOperador(UUID operadorId) {
        return jdbc.sql("DELETE FROM acesso_sessao_operador WHERE operador_id = :operador RETURNING terminal_id")
                .param("operador", operadorId)
                .query(UUID.class)
                .list();
    }
}
