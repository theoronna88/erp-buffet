package com.suxberger.erp.servidor.plataforma.auditoria;

import com.suxberger.erp.servidor.plataforma.Auditoria;
import com.suxberger.erp.servidor.plataforma.Autoria;
import com.suxberger.erp.servidor.plataforma.FonteDeAutoria;
import com.suxberger.erp.servidor.plataforma.Uuids;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
class AuditoriaJdbc implements Auditoria {

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final ObjectProvider<FonteDeAutoria> fonteDeAutoria;

    AuditoriaJdbc(JdbcClient jdbc, JsonMapper json, ObjectProvider<FonteDeAutoria> fonteDeAutoria) {
        this.jdbc = jdbc;
        this.json = json;
        this.fonteDeAutoria = fonteDeAutoria;
    }

    @Override
    @Transactional
    public void registrar(
            String acao,
            String entidade,
            Optional<UUID> entidadeId,
            Optional<UUID> autorizadorId,
            Map<String, ?> detalhes) {
        Autoria autoria =
                fonteDeAutoria.getIfAvailable(() -> () -> Autoria.ANONIMA).atual();
        jdbc.sql("""
                        INSERT INTO plataforma_auditoria
                            (id, terminal_id, operador_id, autorizador_id, acao, entidade, entidade_id, detalhes)
                        VALUES (:id, :terminal, :operador, :autorizador, :acao, :entidade, :entidadeId,
                                CAST(:detalhes AS jsonb))
                        """)
                .param("id", Uuids.novo())
                .param("terminal", autoria.terminalId().orElse(null))
                .param("operador", autoria.operadorId().orElse(null))
                .param("autorizador", autorizadorId.orElse(null))
                .param("acao", acao)
                .param("entidade", entidade)
                .param("entidadeId", entidadeId.orElse(null))
                .param("detalhes", json.writeValueAsString(detalhes))
                .update();
    }
}
