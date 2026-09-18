package com.suxberger.erp.servidor.plataforma.idempotencia;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RepositorioIdempotencia {

    private final JdbcClient jdbc;

    RepositorioIdempotencia(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Reserva a chave na transação atual. Se outra transação já inseriu a mesma chave e ainda não terminou, o
     * PostgreSQL espera por ela. Devolve {@code false} se a chave já estava gravada.
     */
    boolean reservar(UUID chave, String metodo, String caminho, String hashRequisicao) {
        int inseridas = jdbc.sql("""
                        INSERT INTO plataforma_idempotencia (chave, metodo, caminho, hash_requisicao)
                        VALUES (:chave, :metodo, :caminho, :hash)
                        ON CONFLICT (chave) DO NOTHING
                        """)
                .param("chave", chave)
                .param("metodo", metodo)
                .param("caminho", caminho)
                .param("hash", hashRequisicao)
                .update();
        return inseridas == 1;
    }

    void gravarResposta(UUID chave, int statusHttp, String contentType, String location, byte[] corpo) {
        jdbc.sql("""
                        UPDATE plataforma_idempotencia
                           SET status_http = :status, content_type = :contentType, location = :location,
                               corpo_resposta = :corpo, atualizado_em = now()
                         WHERE chave = :chave
                        """)
                .param("status", statusHttp)
                .param("contentType", contentType)
                .param("location", location)
                .param("corpo", corpo)
                .param("chave", chave)
                .update();
    }

    Optional<RespostaGravada> buscar(UUID chave) {
        return jdbc.sql("""
                        SELECT hash_requisicao, status_http, content_type, location, corpo_resposta
                          FROM plataforma_idempotencia WHERE chave = :chave
                        """)
                .param("chave", chave)
                .query((rs, linha) -> new RespostaGravada(
                        rs.getString("hash_requisicao"),
                        Optional.ofNullable(rs.getObject("status_http", Integer.class)),
                        Optional.ofNullable(rs.getString("content_type")),
                        Optional.ofNullable(rs.getString("location")),
                        rs.getBytes("corpo_resposta")))
                .optional();
    }

    int apagarMaisAntigasQue(Duration idade) {
        return jdbc.sql(
                        "DELETE FROM plataforma_idempotencia WHERE criado_em < now() - make_interval(secs => :segundos)")
                .param("segundos", idade.toSeconds())
                .update();
    }
}
