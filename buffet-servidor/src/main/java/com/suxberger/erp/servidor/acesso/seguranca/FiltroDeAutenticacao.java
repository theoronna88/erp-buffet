package com.suxberger.erp.servidor.acesso.seguranca;

import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.erro.CodigoErro;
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
    private final EscritorDeProblemas problemas;

    FiltroDeAutenticacao(TerminalService terminais, EscritorDeProblemas problemas) {
        this.terminais = terminais;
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
        SecurityContextHolder.getContext()
                .setAuthentication(new AutenticacaoDeTerminal(Identidade.soTerminal(terminalId.get())));
        cadeia.doFilter(requisicao, resposta);
    }

    private static Optional<UUID> uuid(String texto) {
        try {
            return Optional.ofNullable(texto).map(UUID::fromString);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
