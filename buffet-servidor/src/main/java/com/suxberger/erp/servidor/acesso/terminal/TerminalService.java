package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TerminalService {

    /** Intervalo mínimo entre gravações de {@code ultimo_contato_em}: evita uma escrita por requisição. */
    static final Duration INTERVALO_REGISTRO_CONTATO = Duration.ofSeconds(30);

    private final TerminalRepository terminais;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    TerminalService(TerminalRepository terminais, ApplicationEventPublisher eventos, Clock relogio) {
        this.terminais = terminais;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public List<com.suxberger.erp.contrato.acesso.Terminal> listar() {
        return terminais.findAllByOrderByNomeAsc().stream()
                .map(TerminalService::paraDto)
                .toList();
    }

    public void revogar(UUID id) {
        Terminal terminal = buscar(id);
        terminal.revogar();
        eventos.publishEvent(new TerminalRevogado(id));
    }

    /** O terminal ativo cuja chave confere. */
    @Transactional(readOnly = true)
    public Optional<Terminal> autenticar(UUID id, String chave) {
        return terminais.findById(id).filter(Terminal::isAtivo).filter(t -> Segredos.confere(chave, t.getChaveHash()));
    }

    /** Registra o último contato do terminal, no máximo a cada {@link #INTERVALO_REGISTRO_CONTATO}. */
    public void registrarContato(UUID id) {
        Instant agora = relogio.instant();
        terminais.findById(id).ifPresent(t -> {
            if (t.getUltimoContatoEm() == null
                    || t.getUltimoContatoEm().plus(INTERVALO_REGISTRO_CONTATO).isBefore(agora)) {
                t.registrarContato(agora, Optional.empty());
            }
        });
    }

    Terminal buscar(UUID id) {
        return terminais
                .findById(id)
                .orElseThrow(
                        () -> new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Terminal não encontrado."));
    }

    static com.suxberger.erp.contrato.acesso.Terminal paraDto(Terminal terminal) {
        return new com.suxberger.erp.contrato.acesso.Terminal(
                terminal.getId(),
                terminal.getNome(),
                terminal.isAtivo(),
                terminal.getUltimoContatoEm(),
                terminal.getVersaoApp(),
                terminal.getTelaInicial(),
                terminal.getConfiguracaoHardware(),
                terminal.getHardwareDetectado());
    }
}
