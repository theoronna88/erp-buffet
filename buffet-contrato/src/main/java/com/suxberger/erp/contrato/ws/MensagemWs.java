package com.suxberger.erp.contrato.ws;

/**
 * Envelope de toda mensagem do WebSocket: {@code {"tipo": "...", "dados": {...}}}. As mensagens são notificações
 * finas; ao recebê-las, o terminal busca o estado atualizado por REST.
 *
 * @param tipo nome de um {@link TipoMensagem}; texto para que um terminal antigo ignore tipos novos em vez de falhar
 * @param dados conteúdo específico do tipo (um {@code record} deste pacote), ou {@code null}
 */
public record MensagemWs(String tipo, Object dados) {

    public static MensagemWs de(TipoMensagem tipo, Object dados) {
        return new MensagemWs(tipo.name(), dados);
    }

    public static MensagemWs de(TipoMensagem tipo) {
        return new MensagemWs(tipo.name(), null);
    }
}
