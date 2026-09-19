package com.suxberger.erp.servidor.acesso.sessao;

import com.suxberger.erp.contrato.acesso.Login;
import com.suxberger.erp.contrato.acesso.Sessao;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.acesso.LiberadoSemLicenca;
import com.suxberger.erp.servidor.acesso.SemOperador;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sessoes")
@LiberadoSemLicenca
class SessaoController {

    private final SessaoService servico;
    private final AcessoApi acesso;

    SessaoController(SessaoService servico, AcessoApi acesso) {
        this.servico = servico;
        this.acesso = acesso;
    }

    /** Login por PIN no terminal autenticado. Substitui a sessão anterior do terminal (troca de operador). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @SemOperador
    Sessao entrar(@Valid @RequestBody Login login) {
        return servico.entrar(acesso.terminalAtual(), login.pin());
    }

    /** Operador logado e permissões efetivas. */
    @GetMapping("/atual")
    Sessao atual() {
        return servico.atual(acesso.operadorAtual().orElseThrow(), servico.expiracaoAPartirDeAgora());
    }

    @DeleteMapping("/atual")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SemOperador
    void sair() {
        servico.sair(acesso.terminalAtual());
    }
}
