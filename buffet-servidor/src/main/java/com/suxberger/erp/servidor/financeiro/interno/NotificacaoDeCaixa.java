package com.suxberger.erp.servidor.financeiro.interno;

import com.suxberger.erp.contrato.ws.CaixaAguardandoAprovacao;
import com.suxberger.erp.contrato.ws.CaixaFechamentoDecidido;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import com.suxberger.erp.servidor.plataforma.NotificadorTerminais;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Avisa os terminais (os gerentes logados veem o aviso) que um caixa espera aprovação. */
@Component
class NotificacaoDeCaixa {

    private final NotificadorTerminais notificador;

    NotificacaoDeCaixa(NotificadorTerminais notificador) {
        this.notificador = notificador;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void aguardandoAprovacao(CaixaAguardandoAprovacaoInterno evento) {
        notificador.enviarParaTodos(
                TipoMensagem.CAIXA_AGUARDANDO_APROVACAO,
                new CaixaAguardandoAprovacao(evento.sessaoId(), evento.terminalId(), evento.diferencaTotal()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void decidido(CaixaFechamentoDecididoInterno evento) {
        notificador.enviarParaTodos(
                TipoMensagem.CAIXA_FECHAMENTO_DECIDIDO,
                new CaixaFechamentoDecidido(evento.sessaoId(), evento.terminalId(), evento.decisao()));
    }
}
