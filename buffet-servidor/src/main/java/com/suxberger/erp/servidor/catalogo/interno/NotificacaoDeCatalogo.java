package com.suxberger.erp.servidor.catalogo.interno;

import com.suxberger.erp.contrato.ws.TipoMensagem;
import com.suxberger.erp.servidor.catalogo.CatalogoAlterado;
import com.suxberger.erp.servidor.plataforma.NotificadorTerminais;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class NotificacaoDeCatalogo {

    private final NotificadorTerminais notificador;

    NotificacaoDeCatalogo(NotificadorTerminais notificador) {
        this.notificador = notificador;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void catalogoAlterado(CatalogoAlterado evento) {
        notificador.enviarParaTodos(TipoMensagem.CATALOGO_ALTERADO, null);
    }
}
