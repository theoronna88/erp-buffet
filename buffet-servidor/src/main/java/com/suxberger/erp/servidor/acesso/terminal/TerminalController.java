package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/terminais")
class TerminalController {

    private final TerminalService servico;

    TerminalController(TerminalService servico) {
        this.servico = servico;
    }

    @GetMapping
    @ExigePermissao(Permissao.CONFIGURAR_TERMINAIS)
    List<Terminal> listar() {
        return servico.listar();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ExigePermissao(Permissao.CONFIGURAR_TERMINAIS)
    void revogar(@PathVariable UUID id) {
        servico.revogar(id);
    }
}
