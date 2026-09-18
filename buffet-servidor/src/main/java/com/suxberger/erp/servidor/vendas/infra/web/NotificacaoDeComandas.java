package com.suxberger.erp.servidor.vendas.infra.web;

import com.suxberger.erp.contrato.ws.ComandaAlterada;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import com.suxberger.erp.servidor.plataforma.NotificadorTerminais;
import com.suxberger.erp.servidor.vendas.ComandaFechada;
import com.suxberger.erp.servidor.vendas.aplicacao.ComandaAlteradaInterna;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Avisa todos os terminais, depois do commit, que uma comanda mudou (notificação fina: eles buscam por REST). */
@Component
class NotificacaoDeComandas {

    private final NotificadorTerminais notificador;

    NotificacaoDeComandas(NotificadorTerminais notificador) {
        this.notificador = notificador;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void comandaFechada(ComandaFechada evento) {
        notificador.enviarParaTodos(
                TipoMensagem.COMANDA_FECHADA,
                new com.suxberger.erp.contrato.ws.ComandaFechada(evento.comandaId(), evento.numero()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void comandaAlterada(ComandaAlteradaInterna evento) {
        notificador.enviarParaTodos(
                TipoMensagem.COMANDA_ALTERADA, new ComandaAlterada(evento.comandaId(), evento.numero()));
    }
}
