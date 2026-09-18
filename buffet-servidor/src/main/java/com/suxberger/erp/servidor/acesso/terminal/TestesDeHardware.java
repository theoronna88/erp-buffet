package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.hardware.ResultadoTesteHardware;
import com.suxberger.erp.contrato.hardware.StatusTesteHardware;
import com.suxberger.erp.contrato.hardware.TesteHardware;
import com.suxberger.erp.contrato.hardware.TipoTesteHardware;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.plataforma.Auditoria;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.plataforma.Uuids;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Testes remotos de hardware: o técnico pede de qualquer máquina, o terminal alvo recebe pelo WebSocket, executa
 * localmente e devolve o resultado. Sem resposta em {@link #PRAZO}, o teste aparece como {@code SEM_RESPOSTA}.
 */
@Service
@Transactional
class TestesDeHardware {

    static final Duration PRAZO = Duration.ofSeconds(20);

    private final JdbcClient jdbc;
    private final TerminalRepository terminais;
    private final AcessoApi acesso;
    private final Auditoria auditoria;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    TestesDeHardware(
            JdbcClient jdbc,
            TerminalRepository terminais,
            AcessoApi acesso,
            Auditoria auditoria,
            ApplicationEventPublisher eventos,
            Clock relogio) {
        this.jdbc = jdbc;
        this.terminais = terminais;
        this.acesso = acesso;
        this.auditoria = auditoria;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    TesteHardware solicitar(UUID terminalId, TipoTesteHardware tipo) {
        terminais
                .findById(terminalId)
                .filter(Terminal::isAtivo)
                .orElseThrow(() -> new ErroNegocioException(
                        CodigoErro.RECURSO_NAO_ENCONTRADO, "Terminal não encontrado ou revogado."));
        UUID id = Uuids.novo();
        Instant agora = relogio.instant();
        jdbc.sql("""
                        INSERT INTO acesso_teste_hardware (id, terminal_id, tipo, status, solicitado_por_id, criado_em)
                        VALUES (:id, :terminal, :tipo, 'SOLICITADO', :operador, :agora)
                        """)
                .param("id", id)
                .param("terminal", terminalId)
                .param("tipo", tipo.name())
                .param("operador", acesso.operadorAtual().orElseThrow())
                .param("agora", Timestamp.from(agora))
                .update();
        auditoria.registrar("TESTAR_HARDWARE", "Terminal", terminalId, Map.of("tipo", tipo.name(), "teste", id));
        eventos.publishEvent(new TesteHardwareSolicitadoInterno(id, terminalId, tipo));
        return consultar(terminalId, id);
    }

    /** Só o terminal alvo responde; resposta repetida (reenvio) não altera o que já foi gravado. */
    void responder(UUID testeId, ResultadoTesteHardware resultado) {
        int alterados = jdbc.sql("""
                        UPDATE acesso_teste_hardware
                           SET status = :status, resultado = :resultado, concluido_em = :agora
                         WHERE id = :id AND terminal_id = :terminal AND status = 'SOLICITADO'
                        """)
                .param("status", resultado.ok() ? StatusTesteHardware.OK.name() : StatusTesteHardware.FALHOU.name())
                .param("resultado", resultado.descricao().strip())
                .param("agora", Timestamp.from(relogio.instant()))
                .param("id", testeId)
                .param("terminal", acesso.terminalAtual())
                .update();
        if (alterados == 0 && buscar(acesso.terminalAtual(), testeId).isEmpty()) {
            throw new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Teste não encontrado.");
        }
    }

    @Transactional(readOnly = true)
    TesteHardware consultar(UUID terminalId, UUID testeId) {
        return buscar(terminalId, testeId)
                .orElseThrow(
                        () -> new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Teste não encontrado."));
    }

    private Optional<TesteHardware> buscar(UUID terminalId, UUID testeId) {
        return jdbc.sql("SELECT * FROM acesso_teste_hardware WHERE id = :id AND terminal_id = :terminal")
                .param("id", testeId)
                .param("terminal", terminalId)
                .query(this::teste)
                .optional();
    }

    private TesteHardware teste(ResultSet rs, int linha) throws SQLException {
        StatusTesteHardware status = StatusTesteHardware.valueOf(rs.getString("status"));
        Instant criadoEm = rs.getTimestamp("criado_em").toInstant();
        if (status == StatusTesteHardware.SOLICITADO && criadoEm.plus(PRAZO).isBefore(relogio.instant())) {
            status = StatusTesteHardware.SEM_RESPOSTA;
        }
        Timestamp concluido = rs.getTimestamp("concluido_em");
        return new TesteHardware(
                rs.getObject("id", UUID.class),
                rs.getObject("terminal_id", UUID.class),
                TipoTesteHardware.valueOf(rs.getString("tipo")),
                status,
                rs.getString("resultado"),
                criadoEm,
                concluido == null ? null : concluido.toInstant());
    }
}
