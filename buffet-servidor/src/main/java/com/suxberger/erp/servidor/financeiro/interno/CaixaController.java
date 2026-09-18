package com.suxberger.erp.servidor.financeiro.interno;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.financeiro.AbrirSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.financeiro.FecharSessaoCaixa;
import com.suxberger.erp.contrato.financeiro.MovimentoAvulso;
import com.suxberger.erp.contrato.financeiro.SessaoCaixa;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.plataforma.Idempotente;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sessão de caixa do terminal (seção 10.5 do plano). */
@RestController
@RequestMapping("/api/v1/caixa/sessoes")
@ExigePermissao(Permissao.OPERAR_CAIXA)
class CaixaController {

    private final CaixaService caixa;

    CaixaController(CaixaService caixa) {
        this.caixa = caixa;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SessaoCaixa abrir(@Valid @RequestBody AbrirSessaoCaixa pedido) {
        return caixa.abrir(pedido.fundoTroco());
    }

    @GetMapping("/atual")
    SessaoCaixa atual() {
        return caixa.atual();
    }

    @PostMapping("/{id}/sangrias")
    @Idempotente
    @ExigePermissao(value = Permissao.SANGRIA, permiteAutorizacao = true)
    SessaoCaixa sangria(@PathVariable UUID id, @Valid @RequestBody MovimentoAvulso sangria) {
        return caixa.sangria(id, sangria.valor(), sangria.motivo());
    }

    @PostMapping("/{id}/suprimentos")
    @Idempotente
    SessaoCaixa suprimento(@PathVariable UUID id, @Valid @RequestBody MovimentoAvulso suprimento) {
        return caixa.suprimento(id, suprimento.valor(), suprimento.motivo());
    }

    @PostMapping("/{id}/fechamento")
    @Idempotente
    ConferenciaCaixa fechar(@PathVariable UUID id, @Valid @RequestBody FecharSessaoCaixa fechamento) {
        return caixa.fechar(id, fechamento.contado());
    }
}
