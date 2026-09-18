package com.suxberger.erp.servidor.plataforma;

import com.suxberger.erp.contrato.ws.TipoMensagem;
import java.util.UUID;

/**
 * Envia notificações aos terminais conectados pelo WebSocket. Chame depois do commit (por exemplo num
 * {@code @TransactionalEventListener}), para não anunciar uma mudança que ainda pode ser desfeita.
 */
public interface NotificadorTerminais {

    void enviarParaTodos(TipoMensagem tipo, Object dados);

    void enviarPara(UUID terminalId, TipoMensagem tipo, Object dados);

    /** Fecha as conexões do terminal (revogado): ao reconectar, ele descobre que precisa parear de novo. */
    void desconectar(UUID terminalId);
}
