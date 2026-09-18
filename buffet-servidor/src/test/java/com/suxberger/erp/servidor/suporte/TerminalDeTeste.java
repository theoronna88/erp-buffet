package com.suxberger.erp.servidor.suporte;

import com.suxberger.erp.contrato.api.Cabecalhos;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Terminal pareado nos testes, com a sessão de operador opcional. */
public record TerminalDeTeste(UUID id, String chave, Optional<String> token) {

    public TerminalDeTeste comSessao(String token) {
        return new TerminalDeTeste(id, chave, Optional.of(token));
    }

    public TerminalDeTeste semSessao() {
        return new TerminalDeTeste(id, chave, Optional.empty());
    }

    public Map<String, String> cabecalhos() {
        Map<String, String> cabecalhos = new HashMap<>();
        cabecalhos.put(Cabecalhos.TERMINAL_ID, id.toString());
        cabecalhos.put(Cabecalhos.TERMINAL_CHAVE, chave);
        token.ifPresent(t -> cabecalhos.put(Cabecalhos.AUTORIZACAO, Cabecalhos.PREFIXO_BEARER + t));
        return cabecalhos;
    }

    public Map<String, String> cabecalhosCom(String nome, String valor) {
        Map<String, String> cabecalhos = cabecalhos();
        cabecalhos.put(nome, valor);
        return cabecalhos;
    }
}
