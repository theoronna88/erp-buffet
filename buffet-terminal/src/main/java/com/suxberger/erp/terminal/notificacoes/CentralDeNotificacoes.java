package com.suxberger.erp.terminal.notificacoes;

import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import tools.jackson.databind.json.JsonMapper;

/** Distribui as notificações do WebSocket às telas, na thread da interface. */
public class CentralDeNotificacoes {

    private final Map<String, List<Consumer<MensagemWs>>> assinantes = new ConcurrentHashMap<>();
    private final Executor interfaceGrafica;
    private final JsonMapper json;

    public CentralDeNotificacoes(Executor interfaceGrafica, JsonMapper json) {
        this.interfaceGrafica = interfaceGrafica;
        this.json = json;
    }

    /** Devolve a ação que cancela a assinatura (chame quando a tela sair). */
    public Runnable assinar(TipoMensagem tipo, Consumer<MensagemWs> assinante) {
        List<Consumer<MensagemWs>> lista = assinantes.computeIfAbsent(tipo.name(), t -> new CopyOnWriteArrayList<>());
        lista.add(assinante);
        return () -> lista.remove(assinante);
    }

    /** Chamado pela thread do WebSocket. Tipos desconhecidos (servidor mais novo) são ignorados. */
    public void publicar(MensagemWs mensagem) {
        List<Consumer<MensagemWs>> lista = assinantes.get(mensagem.tipo());
        if (lista != null && !lista.isEmpty()) {
            interfaceGrafica.execute(() -> lista.forEach(a -> a.accept(mensagem)));
        }
    }

    /** Converte os dados da mensagem no {@code record} do contrato. */
    public <T> T dados(MensagemWs mensagem, Class<T> tipo) {
        return json.convertValue(mensagem.dados(), tipo);
    }
}
