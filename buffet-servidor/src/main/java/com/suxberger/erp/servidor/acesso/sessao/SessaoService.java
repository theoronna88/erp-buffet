package com.suxberger.erp.servidor.acesso.sessao;

import com.suxberger.erp.contrato.acesso.OperadorResumo;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.Sessao;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.ws.SessaoEncerrada;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import com.suxberger.erp.servidor.acesso.operador.Operador;
import com.suxberger.erp.servidor.acesso.operador.OperadorAlterado;
import com.suxberger.erp.servidor.acesso.operador.OperadorService;
import com.suxberger.erp.servidor.acesso.papel.PapelService;
import com.suxberger.erp.servidor.acesso.terminal.Segredos;
import com.suxberger.erp.servidor.acesso.terminal.TerminalRevogado;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.plataforma.NotificadorTerminais;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login por PIN e sessões de operador (seção 9.5 do plano). Uma sessão por terminal: logar outro operador no mesmo
 * terminal é a troca rápida de operador. A validade é deslizante: cada requisição a renova.
 */
@Service
@Transactional
public class SessaoService {

    private final RepositorioDeSessoes sessoes;
    private final OperadorService operadores;
    private final PapelService papeis;
    private final NotificadorTerminais notificador;
    private final Clock relogio;
    private final Duration validade;
    private final BloqueioDeLogin bloqueio;

    SessaoService(
            RepositorioDeSessoes sessoes,
            OperadorService operadores,
            PapelService papeis,
            NotificadorTerminais notificador,
            Clock relogio,
            @Value("${buffet.acesso.validade-sessao:PT60M}") Duration validade,
            @Value("${buffet.acesso.tentativas-pin:5}") int tentativas,
            @Value("${buffet.acesso.bloqueio-login:PT60S}") Duration bloqueio) {
        this.sessoes = sessoes;
        this.operadores = operadores;
        this.papeis = papeis;
        this.notificador = notificador;
        this.relogio = relogio;
        this.validade = validade;
        this.bloqueio = new BloqueioDeLogin(tentativas, bloqueio);
    }

    public Sessao entrar(UUID terminalId, String pin) {
        Instant agora = relogio.instant();
        exigirDesbloqueado(terminalId, agora);
        Optional<Operador> operador = operadores.porPin(pin);
        if (operador.isEmpty()) {
            bloqueio.registrarFalha(terminalId, agora);
            throw new ErroNegocioException(CodigoErro.PIN_INVALIDO, "PIN não reconhecido.");
        }
        bloqueio.registrarSucesso(terminalId);

        String token = Segredos.novoSegredo();
        Instant expiraEm = agora.plus(validade);
        sessoes.abrir(new SessaoAberta(Segredos.hash(token), operador.get().getId(), terminalId, expiraEm), agora);
        return sessao(token, expiraEm, operador.get());
    }

    /**
     * Autorização de gerente: o operador dono do PIN, se tiver ao menos uma das permissões. PIN errado conta para o
     * bloqueio do terminal, como no login.
     */
    public UUID autorizar(UUID terminalId, String pin, Set<Permissao> exigidas) {
        Instant agora = relogio.instant();
        exigirDesbloqueado(terminalId, agora);
        Optional<Operador> autorizador = operadores.porPin(pin);
        if (autorizador.isEmpty()) {
            bloqueio.registrarFalha(terminalId, agora);
            throw new ErroNegocioException(CodigoErro.AUTORIZACAO_NEGADA, "PIN do autorizador não reconhecido.");
        }
        if (Collections.disjoint(papeis.permissoesDe(autorizador.get().getPapeis()), exigidas)) {
            throw new ErroNegocioException(
                    CodigoErro.AUTORIZACAO_NEGADA, "O autorizador não tem permissão para esta ação.");
        }
        return autorizador.get().getId();
    }

    /** Valida o token do terminal e renova a sessão. Vazio se expirou, foi encerrada ou o operador foi desativado. */
    public Optional<OperadorLogado> validar(UUID terminalId, String token) {
        Instant agora = relogio.instant();
        String hash = Segredos.hash(token);
        return sessoes.buscar(hash, terminalId, agora)
                .flatMap(sessao -> operadores.ativo(sessao.operadorId()).map(operador -> {
                    renovar(sessao, agora);
                    return new OperadorLogado(
                            operador.getId(), operador.getNome(), papeis.permissoesDe(operador.getPapeis()));
                }));
    }

    @Transactional(readOnly = true)
    public Sessao atual(UUID operadorId, Instant expiraEm) {
        return sessao(null, expiraEm, operadores.ativo(operadorId).orElseThrow());
    }

    public void sair(UUID terminalId) {
        sessoes.encerrarDoTerminal(terminalId);
    }

    public Instant expiracaoAPartirDeAgora() {
        return relogio.instant().plus(validade);
    }

    @ApplicationModuleListener
    void operadorAlterado(OperadorAlterado evento) {
        List<UUID> terminais = sessoes.encerrarDoOperador(evento.operadorId());
        SessaoEncerrada dados = new SessaoEncerrada(evento.operadorId());
        terminais.forEach(t -> notificador.enviarPara(t, TipoMensagem.SESSAO_ENCERRADA, dados));
    }

    @ApplicationModuleListener
    void terminalRevogado(TerminalRevogado evento) {
        sessoes.encerrarDoTerminal(evento.terminalId());
    }

    private void exigirDesbloqueado(UUID terminalId, Instant agora) {
        bloqueio.bloqueadoAte(terminalId, agora).ifPresent(ate -> {
            throw new ErroNegocioException(
                    CodigoErro.LOGIN_BLOQUEADO,
                    "Muitas tentativas com PIN errado. Tente de novo em "
                            + Duration.between(agora, ate).toSeconds()
                            + " s.");
        });
    }

    /** Renova só depois de passado um minuto, para não escrever a cada requisição. */
    private void renovar(SessaoAberta sessao, Instant agora) {
        Instant novaExpiracao = agora.plus(validade);
        if (Duration.between(sessao.expiraEm(), novaExpiracao).compareTo(Duration.ofMinutes(1)) > 0) {
            sessoes.renovar(sessao.tokenHash(), agora, novaExpiracao);
        }
    }

    private Sessao sessao(String token, Instant expiraEm, Operador operador) {
        return new Sessao(
                token,
                expiraEm,
                new OperadorResumo(operador.getId(), operador.getNome()),
                papeis.permissoesDe(operador.getPapeis()));
    }
}
