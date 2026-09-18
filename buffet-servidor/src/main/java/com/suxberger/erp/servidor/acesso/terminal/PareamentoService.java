package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.acesso.CodigoPareamento;
import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.GerarCodigoPareamento;
import com.suxberger.erp.contrato.acesso.UsoDePareamento;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pareamento de terminais (seção 9.5 do plano): a gerência gera um código; no primeiro uso, o terminal troca o
 * código por {@code terminalId} + chave. Com {@code terminalId} no pedido, o PC novo substitui a máquina de um
 * terminal existente e herda nome e configuração.
 */
@Service
@Transactional
public class PareamentoService {

    static final Duration VALIDADE = Duration.ofMinutes(15);

    private final CodigoDePareamentoRepository codigos;
    private final TerminalRepository terminais;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    PareamentoService(
            CodigoDePareamentoRepository codigos,
            TerminalRepository terminais,
            ApplicationEventPublisher eventos,
            Clock relogio) {
        this.codigos = codigos;
        this.terminais = terminais;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    public CodigoPareamento gerar(GerarCodigoPareamento pedido, Optional<UUID> operadorId) {
        return gerar(pedido, operadorId, VALIDADE);
    }

    CodigoPareamento gerar(GerarCodigoPareamento pedido, Optional<UUID> operadorId, Duration validade) {
        Optional<UUID> substituir = Optional.ofNullable(pedido.terminalId());
        substituir.ifPresent(id -> {
            if (!terminais.existsById(id)) {
                throw new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Terminal não encontrado.");
            }
        });
        String nome = pedido.nomeTerminal() == null || pedido.nomeTerminal().isBlank()
                ? "Terminal novo"
                : pedido.nomeTerminal().strip();
        CodigoDePareamento codigo = codigos.save(new CodigoDePareamento(
                Segredos.novoCodigoDePareamento(),
                operadorId,
                nome,
                substituir,
                relogio.instant().plus(validade)));
        return new CodigoPareamento(codigo.getCodigo(), codigo.getExpiraEm());
    }

    public CredenciaisTerminal usar(String codigoInformado, UsoDePareamento uso) {
        Instant agora = relogio.instant();
        CodigoDePareamento codigo = codigos.findByCodigo(normalizar(codigoInformado))
                .filter(c -> c.utilizavel(agora))
                .orElseThrow(() -> new ErroNegocioException(
                        CodigoErro.CODIGO_PAREAMENTO_INVALIDO,
                        "Código de pareamento inválido, expirado ou já usado. Gere outro na gerência."));

        String chave = Segredos.novoSegredo();
        Terminal terminal = codigo.terminalASubstituir()
                .map(id -> {
                    Terminal existente = terminais.findById(id).orElseThrow();
                    existente.substituirMaquina(Segredos.hash(chave), uso.versaoApp());
                    eventos.publishEvent(new TerminalRevogado(id));
                    return existente;
                })
                .orElseGet(() ->
                        terminais.save(new Terminal(codigo.getNomeTerminal(), Segredos.hash(chave), uso.versaoApp())));
        codigo.usar(agora, terminal.getId());
        return new CredenciaisTerminal(terminal.getId(), chave, terminal.getNome());
    }

    @Transactional(readOnly = true)
    public boolean existeTerminalAtivo() {
        return terminais.existsByAtivoTrue();
    }

    /** Códigos são digitados à mão: ignora caixa, espaços e hífens. */
    static String normalizar(String codigo) {
        return codigo.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }
}
