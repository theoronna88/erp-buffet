package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.ConfiguracaoDoTerminal;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.HardwareDetectado;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.acesso.SemOperador;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/terminais")
class TerminalController {

    private final TerminalService terminais;
    private final ConfiguracaoDeTerminalService configuracoes;
    private final AcessoApi acesso;

    TerminalController(TerminalService terminais, ConfiguracaoDeTerminalService configuracoes, AcessoApi acesso) {
        this.terminais = terminais;
        this.configuracoes = configuracoes;
        this.acesso = acesso;
    }

    @GetMapping
    @ExigePermissao(Permissao.CONFIGURAR_TERMINAIS)
    List<Terminal> listar() {
        return terminais.listar();
    }

    /** Configuração de hardware e tela inicial do próprio terminal, sem operador logado. */
    @GetMapping("/eu")
    @SemOperador
    ConfiguracaoDoTerminal eu() {
        return configuracoes.doTerminal(acesso.terminalAtual());
    }

    /** O terminal informa as portas seriais e impressoras que encontrou no computador. */
    @PutMapping("/eu/hardware-detectado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SemOperador
    void hardwareDetectado(@Valid @RequestBody HardwareDetectado detectado) {
        configuracoes.informarHardwareDetectado(acesso.terminalAtual(), detectado);
    }

    @GetMapping("/{id}/configuracao")
    @ExigePermissao(Permissao.CONFIGURAR_TERMINAIS)
    Terminal configuracao(@PathVariable UUID id) {
        return configuracoes.configuracao(id);
    }

    @PutMapping("/{id}/configuracao")
    @ExigePermissao(Permissao.CONFIGURAR_TERMINAIS)
    Terminal alterar(@PathVariable UUID id, @Valid @RequestBody AlterarTerminal alteracao) {
        return configuracoes.alterar(id, alteracao);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ExigePermissao(Permissao.CONFIGURAR_TERMINAIS)
    void revogar(@PathVariable UUID id) {
        terminais.revogar(id);
    }
}
