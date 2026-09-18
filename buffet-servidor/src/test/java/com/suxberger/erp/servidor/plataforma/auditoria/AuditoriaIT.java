package com.suxberger.erp.servidor.plataforma.auditoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.servidor.TestcontainersConfiguration;
import com.suxberger.erp.servidor.plataforma.Auditoria;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AuditoriaIT {

    @Autowired
    private Auditoria auditoria;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private TransactionTemplate transacao;

    private UUID comandaId;

    @BeforeEach
    void preparar() {
        comandaId = UUID.randomUUID();
    }

    @Test
    void gravaAcaoEntidadeAutorizadorEDetalhesEmJson() {
        UUID gerente = UUID.randomUUID();

        auditoria.registrar(
                "CANCELAR_ITEM", "Comanda", Optional.of(comandaId), Optional.of(gerente), Map.of("motivo", "erro"));

        var registro = jdbc.sql("SELECT acao, autorizador_id, detalhes->>'motivo' AS motivo FROM plataforma_auditoria"
                        + " WHERE entidade_id = :id")
                .param("id", comandaId)
                .query((rs, n) -> Map.of(
                        "acao", rs.getString("acao"),
                        "autorizador", rs.getObject("autorizador_id", UUID.class),
                        "motivo", rs.getString("motivo")))
                .single();
        assertThat(registro)
                .containsEntry("acao", "CANCELAR_ITEM")
                .containsEntry("autorizador", gerente)
                .containsEntry("motivo", "erro");
    }

    @Test
    void registroAcompanhaATransacaoDeQuemChama() {
        assertThatThrownBy(() -> transacao.executeWithoutResult(status -> {
                    auditoria.registrar("FECHAR_COMANDA", "Comanda", comandaId, Map.of());
                    throw new IllegalStateException("ação desfeita");
                }))
                .isInstanceOf(IllegalStateException.class);

        assertThat(contar()).isZero();
    }

    @Test
    void trilhaNaoPodeSerAlteradaNemApagada() {
        auditoria.registrar("FECHAR_COMANDA", "Comanda", comandaId, Map.of());

        assertThatThrownBy(() -> jdbc.sql("UPDATE plataforma_auditoria SET acao = 'X' WHERE entidade_id = :id")
                        .param("id", comandaId)
                        .update())
                .hasMessageContaining("somente inclusão");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM plataforma_auditoria WHERE entidade_id = :id")
                        .param("id", comandaId)
                        .update())
                .hasMessageContaining("somente inclusão");
        assertThat(contar()).isEqualTo(1);
    }

    private long contar() {
        return jdbc.sql("SELECT count(*) FROM plataforma_auditoria WHERE entidade_id = :id")
                .param("id", comandaId)
                .query(Long.class)
                .single();
    }
}
