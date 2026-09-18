package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.acesso.CodigoPareamento;
import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.GerarCodigoPareamento;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.UsoDePareamento;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.acesso.seguranca.Publico;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pareamentos")
class PareamentoController {

    private final PareamentoService servico;
    private final AcessoApi acesso;

    PareamentoController(PareamentoService servico, AcessoApi acesso) {
        this.servico = servico;
        this.acesso = acesso;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @ExigePermissao(Permissao.CONFIGURAR_TERMINAIS)
    CodigoPareamento gerar(@Valid @RequestBody GerarCodigoPareamento pedido) {
        return servico.gerar(pedido, acesso.operadorAtual());
    }

    /** Público: o terminal novo ainda não tem credenciais. */
    @PostMapping("/{codigo}/uso")
    @Publico
    CredenciaisTerminal usar(@PathVariable String codigo, @Valid @RequestBody UsoDePareamento uso) {
        return servico.usar(codigo, uso);
    }
}
