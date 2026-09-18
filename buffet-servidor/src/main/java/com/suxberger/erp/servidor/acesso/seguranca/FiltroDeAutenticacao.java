package com.suxberger.erp.servidor.acesso.seguranca;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.sessao.SessaoService;
import com.suxberger.erp.servidor.acesso.terminal.TerminalService;
import com.suxberger.erp.servidor.plataforma.web.EscritorDeProblemas;
import com.suxberger.erp.servidor.plataforma.web.Problemas;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autentica o terminal pelos cabeçalhos {@code X-Terminal-Id} e {@code X-Terminal-Chave} (seção 9.5 do plano).
 * Cabeçalhos presentes mas inválidos (terminal revogado, chave errada) recebem {@code TERMINAL_NAO_AUTORIZADO}, que
 * leva o aplicativo de volta ao pareamento. Sem cabeçalhos, a requisição segue anônima e só alcança o que é público.
 */
class FiltroDeAutenticacao extends OncePerRequestFilter {

    private final TerminalService terminais;
    private final SessaoService sessoes;
    private final EscritorDeProblemas problemas;

    FiltroDeAutenticacao(TerminalService terminais, SessaoService sessoes, EscritorDeProblemas problemas) {
        this.terminais = terminais;
        this.sessoes = sessoes;
        this.problemas = problemas;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String id = requisicao.getHeader(Cabecalhos.TERMINAL_ID);
        String chave = requisicao.getHeader(Cabecalhos.TERMINAL_CHAVE);
        if (id == null && chave == null) {
            cadeia.doFilter(requisicao, resposta);
            return;
        }
        Optional<UUID> terminalId = uuid(id).filter(
                        t -> chave != null && terminais.autenticar(t, chave).isPresent());
        if (terminalId.isEmpty()) {
            problemas.escrever(
                    requisicao,
                    resposta,
                    Problemas.de(
                            CodigoErro.TERMINAL_NAO_AUTORIZADO,
                            "Terminal não reconhecido ou revogado. Faça o pareamento de novo."));
            return;
        }
        terminais.registrarContato(terminalId.get());
        // Token ausente, expirado ou encerrado: segue só com o terminal; endpoints que exigem operador respondem
        // SESSAO_NECESSARIA e o terminal volta ao login.
        Identidade identidade = token(requisicao)
                .flatMap(token -> sessoes.validar(terminalId.get(), token))
                .map(o -> new Identidade(terminalId.get(), Optional.of(o.operadorId()), o.permissoes()))
                .orElseGet(() -> Identidade.soTerminal(terminalId.get()));
        SecurityContextHolder.getContext().setAuthentication(new AutenticacaoDeTerminal(identidade));
        cadeia.doFilter(requisicao, resposta);
    }

    private static Optional<String> token(HttpServletRequest requisicao) {
        return Optional.ofNullable(requisicao.getHeader(Cabecalhos.AUTORIZACAO))
                .filter(v -> v.startsWith(Cabecalhos.PREFIXO_BEARER))
                .map(v -> v.substring(Cabecalhos.PREFIXO_BEARER.length()).strip())
                .filter(t -> !t.isEmpty());
    }

    private static Optional<UUID> uuid(String texto) {
        try {
            return Optional.ofNullable(texto).map(UUID::fromString);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
