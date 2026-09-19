package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.ParearTerminal;
import com.suxberger.erp.contrato.acesso.TerminalCadastrado;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.LicencaApi;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pareamento de terminais pelo técnico (seção 9.5 do plano, revisada): no terminal novo, ele informa o endereço do
 * servidor, a senha de instalação do restaurante (definida ao instalar o servidor) e o nome do terminal. Com
 * "substituir máquina", o PC novo assume um terminal existente e herda nome e configuração.
 *
 * <p>Terminais novos contam na licença: acima do limite configurado, o pareamento é recusado. Senha errada seguidas
 * vezes bloqueia novas tentativas daquele endereço por um tempo.
 */
@Service
@Transactional
public class PareamentoService {

    private static final Logger log = LoggerFactory.getLogger(PareamentoService.class);

    private record Tentativas(int falhas, Instant bloqueadoAte) {}

    private final TerminalRepository terminais;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;
    private final String senhaInstalacao;
    private final LicencaApi licenca;
    private final int tentativasPermitidas;
    private final Duration bloqueio;
    private final Map<String, Tentativas> tentativasPorOrigem = new ConcurrentHashMap<>();

    PareamentoService(
            TerminalRepository terminais,
            ApplicationEventPublisher eventos,
            Clock relogio,
            @Value("${buffet.instalacao.senha:}") String senhaInstalacao,
            LicencaApi licenca,
            @Value("${buffet.instalacao.tentativas:5}") int tentativasPermitidas,
            @Value("${buffet.instalacao.bloqueio:PT5M}") Duration bloqueio) {
        this.terminais = terminais;
        this.eventos = eventos;
        this.relogio = relogio;
        this.senhaInstalacao = senhaInstalacao;
        this.licenca = licenca;
        this.tentativasPermitidas = tentativasPermitidas;
        this.bloqueio = bloqueio;
    }

    @EventListener(ApplicationReadyEvent.class)
    void avisarSeDesativado() {
        if (senhaInstalacao.isBlank()) {
            log.warn("BUFFET_SENHA_INSTALACAO não definida: nenhum terminal poderá ser pareado.");
        }
    }

    /** Terminais existentes, para o técnico escolher qual máquina está substituindo. */
    @Transactional(readOnly = true)
    public List<TerminalCadastrado> terminais(String senha, String origem) {
        exigirSenha(senha, origem);
        return terminais.findAllByOrderByNomeAsc().stream()
                .map(t -> new TerminalCadastrado(t.getId(), t.getNome(), t.isAtivo(), t.getUltimoContatoEm()))
                .toList();
    }

    public CredenciaisTerminal parear(ParearTerminal pedido, String origem) {
        exigirSenha(pedido.senhaInstalacao(), origem);
        String chave = Segredos.novoSegredo();
        Terminal terminal;
        if (pedido.substituirTerminalId() != null) {
            terminal = terminais
                    .findById(pedido.substituirTerminalId())
                    .orElseThrow(() ->
                            new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Terminal não encontrado."));
            if (!terminal.isAtivo()) {
                exigirVagaNaLicenca();
            }
            terminal.substituirMaquina(Segredos.hash(chave), pedido.versaoApp());
            eventos.publishEvent(new TerminalRevogado(terminal.getId()));
        } else {
            String nome =
                    pedido.nomeTerminal() == null ? "" : pedido.nomeTerminal().strip();
            if (nome.isEmpty()) {
                throw new ErroNegocioException(CodigoErro.REQUISICAO_INVALIDA, "Informe o nome do terminal.");
            }
            exigirVagaNaLicenca();
            terminal = terminais.save(new Terminal(nome, Segredos.hash(chave), pedido.versaoApp()));
        }
        log.info("Terminal \"{}\" pareado a partir de {}", terminal.getNome(), origem);
        return new CredenciaisTerminal(terminal.getId(), chave, terminal.getNome());
    }

    private void exigirVagaNaLicenca() {
        int maximoTerminais = licenca.maximoTerminais();
        if (maximoTerminais > 0 && terminais.countByAtivoTrue() >= maximoTerminais) {
            throw new ErroNegocioException(
                    CodigoErro.LIMITE_DE_TERMINAIS,
                    "A licença permite " + maximoTerminais
                            + " terminais ativos. Revogue um terminal ou amplie a licença.");
        }
    }

    private void exigirSenha(String senha, String origem) {
        Instant agora = relogio.instant();
        if (senhaInstalacao.isBlank()) {
            throw new ErroNegocioException(
                    CodigoErro.PAREAMENTO_DESATIVADO,
                    "O servidor foi instalado sem senha de instalação. Chame o técnico.");
        }
        Tentativas tentativas = tentativasPorOrigem.get(origem);
        if (tentativas != null
                && tentativas.bloqueadoAte() != null
                && tentativas.bloqueadoAte().isAfter(agora)) {
            throw new ErroNegocioException(
                    CodigoErro.INSTALACAO_BLOQUEADA,
                    "Muitas tentativas com a senha de instalação errada. Tente de novo em "
                            + Duration.between(agora, tentativas.bloqueadoAte()).toMinutes()
                            + " min.");
        }
        if (!confere(senha)) {
            tentativasPorOrigem.compute(origem, (o, atual) -> {
                int falhas = (atual == null || atual.bloqueadoAte() != null ? 0 : atual.falhas()) + 1;
                return falhas >= tentativasPermitidas
                        ? new Tentativas(0, agora.plus(bloqueio))
                        : new Tentativas(falhas, null);
            });
            log.warn("Senha de instalação errada vinda de {}", origem);
            throw new ErroNegocioException(CodigoErro.SENHA_INSTALACAO_INVALIDA, "Senha de instalação incorreta.");
        }
        tentativasPorOrigem.remove(origem);
    }

    /** Comparação em tempo constante. */
    private boolean confere(String senha) {
        return senha != null
                && MessageDigest.isEqual(
                        senha.getBytes(StandardCharsets.UTF_8), senhaInstalacao.getBytes(StandardCharsets.UTF_8));
    }
}
