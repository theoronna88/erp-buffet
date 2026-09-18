package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.ws.ConfigTerminalAlterada;
import com.suxberger.erp.contrato.ws.TesteHardwareSolicitado;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import com.suxberger.erp.servidor.acesso.impressora.ImpressoraAlterada;
import com.suxberger.erp.servidor.acesso.impressora.ImpressoraService;
import com.suxberger.erp.servidor.plataforma.NotificadorTerminais;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Avisa, depois do commit, os terminais cuja configuração mudou: eles buscam e reaplicam sem reiniciar. */
@Component
class NotificacaoDeConfiguracao {

    private final NotificadorTerminais notificador;
    private final ImpressoraService impressoras;

    NotificacaoDeConfiguracao(NotificadorTerminais notificador, ImpressoraService impressoras) {
        this.notificador = notificador;
        this.impressoras = impressoras;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void configuracaoAlterada(ConfiguracaoDeTerminalAlterada evento) {
        avisar(evento.terminalId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void impressoraAlterada(ImpressoraAlterada evento) {
        impressoras.terminaisQueUsam(evento.impressoraId()).forEach(this::avisar);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void terminalRevogado(TerminalRevogado evento) {
        notificador.desconectar(evento.terminalId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void testeSolicitado(TesteHardwareSolicitadoInterno evento) {
        notificador.enviarPara(
                evento.terminalId(),
                TipoMensagem.TESTE_HARDWARE_SOLICITADO,
                new TesteHardwareSolicitado(evento.testeId(), evento.tipo()));
    }

    private void avisar(UUID terminalId) {
        notificador.enviarPara(
                terminalId, TipoMensagem.CONFIG_TERMINAL_ALTERADA, new ConfigTerminalAlterada(terminalId));
    }
}
