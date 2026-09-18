package com.suxberger.erp.servidor.acesso.sessao;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bloqueio temporário do login após PINs errados seguidos (seção 9.5 do plano). Conta por terminal: como o login é
 * só pelo PIN, um PIN errado não identifica o operador. Em memória: reiniciar o servidor zera as contagens.
 */
class BloqueioDeLogin {

    private record Tentativas(int falhas, Instant bloqueadoAte) {}

    private final int limite;
    private final Duration duracao;
    private final Map<UUID, Tentativas> porTerminal = new ConcurrentHashMap<>();

    BloqueioDeLogin(int limite, Duration duracao) {
        this.limite = limite;
        this.duracao = duracao;
    }

    /** Até quando o login deste terminal está bloqueado, se estiver. */
    Optional<Instant> bloqueadoAte(UUID terminalId, Instant agora) {
        return Optional.ofNullable(porTerminal.get(terminalId))
                .map(Tentativas::bloqueadoAte)
                .filter(ate -> ate != null && ate.isAfter(agora));
    }

    void registrarFalha(UUID terminalId, Instant agora) {
        porTerminal.compute(terminalId, (id, atual) -> {
            int falhas = (atual == null || expirou(atual, agora) ? 0 : atual.falhas()) + 1;
            return falhas >= limite
                    ? new Tentativas(0, agora.plus(duracao))
                    : new Tentativas(falhas, atual == null ? null : atual.bloqueadoAte());
        });
    }

    void registrarSucesso(UUID terminalId) {
        porTerminal.remove(terminalId);
    }

    private static boolean expirou(Tentativas tentativas, Instant agora) {
        return tentativas.bloqueadoAte() != null && !tentativas.bloqueadoAte().isAfter(agora);
    }
}
