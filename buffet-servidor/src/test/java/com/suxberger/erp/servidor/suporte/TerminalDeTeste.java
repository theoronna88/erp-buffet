package com.suxberger.erp.servidor.suporte;

import com.suxberger.erp.contrato.api.Cabecalhos;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Terminal pareado nos testes, com a sessão de operador opcional. */
public record TerminalDeTeste(UUID id, String chave, Optional<String> token, Optional<String> autorizador) {

    public TerminalDeTeste(UUID id, String chave, Optional<String> token) {
        this(id, chave, token, Optional.empty());
    }

    public TerminalDeTeste comSessao(String token) {
        return new TerminalDeTeste(id, chave, Optional.of(token), autorizador);
    }

    public TerminalDeTeste semSessao() {
        return new TerminalDeTeste(id, chave, Optional.empty(), autorizador);
    }

    /** O mesmo terminal enviando também o PIN de um autorizador nas próximas requisições. */
    public TerminalDeTeste withAutorizador(String pin) {
        return new TerminalDeTeste(id, chave, token, Optional.of(pin));
    }

    public Map<String, String> cabecalhos() {
        Map<String, String> cabecalhos = new HashMap<>();
        cabecalhos.put(Cabecalhos.TERMINAL_ID, id.toString());
        cabecalhos.put(Cabecalhos.TERMINAL_CHAVE, chave);
        token.ifPresent(t -> cabecalhos.put(Cabecalhos.AUTORIZACAO, Cabecalhos.PREFIXO_BEARER + t));
        autorizador.ifPresent(pin -> cabecalhos.put(Cabecalhos.AUTORIZADOR_PIN, pin));
        return cabecalhos;
    }

    public Map<String, String> cabecalhosCom(String nome, String valor) {
        Map<String, String> cabecalhos = cabecalhos();
        cabecalhos.put(nome, valor);
        return cabecalhos;
    }
}
