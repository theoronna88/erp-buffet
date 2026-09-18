package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.acesso.AcessoDeInstalacao;
import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.ParearTerminal;
import com.suxberger.erp.contrato.acesso.TerminalCadastrado;
import com.suxberger.erp.servidor.acesso.seguranca.Publico;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Pareamento pelo técnico, com a senha de instalação. Público: o terminal novo ainda não tem credenciais. */
@RestController
@RequestMapping("/api/v1/instalacao")
class InstalacaoController {

    private final PareamentoService pareamento;

    InstalacaoController(PareamentoService pareamento) {
        this.pareamento = pareamento;
    }

    /** Terminais existentes, para "substituir máquina". */
    @PostMapping("/terminais")
    @Publico
    List<TerminalCadastrado> terminais(@Valid @RequestBody AcessoDeInstalacao acesso, HttpServletRequest requisicao) {
        return pareamento.terminais(acesso.senhaInstalacao(), requisicao.getRemoteAddr());
    }

    @PostMapping("/pareamento")
    @Publico
    CredenciaisTerminal parear(@Valid @RequestBody ParearTerminal pedido, HttpServletRequest requisicao) {
        return pareamento.parear(pedido, requisicao.getRemoteAddr());
    }
}
