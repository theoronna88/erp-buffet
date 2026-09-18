package com.suxberger.erp.servidor.acesso.operador;

import com.suxberger.erp.contrato.acesso.Operador;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.SalvarOperador;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.acesso.papel.LimiteDeDelegacao;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operadores")
@ExigePermissao(Permissao.GERENCIAR_OPERADORES)
class OperadorController {

    private final OperadorService servico;
    private final LimiteDeDelegacao limite;
    private final AcessoApi acesso;

    OperadorController(OperadorService servico, LimiteDeDelegacao limite, AcessoApi acesso) {
        this.servico = servico;
        this.limite = limite;
        this.acesso = acesso;
    }

    @GetMapping
    List<Operador> listar() {
        return servico.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Operador criar(@Valid @RequestBody SalvarOperador dados) {
        limite.exigirPodeAtribuir(dados.papeis());
        return servico.criar(dados);
    }

    @PutMapping("/{id}")
    Operador alterar(@PathVariable UUID id, @Valid @RequestBody SalvarOperador dados) {
        // Também não se altera (nem troca o PIN de) quem tem mais permissões: o gerente não mexe no técnico.
        limite.exigirPodeAtribuir(servico.papeisDe(id));
        limite.exigirPodeAtribuir(dados.papeis());
        if (acesso.operadorAtual().filter(id::equals).isPresent() && !dados.ativo()) {
            throw new ErroNegocioException(CodigoErro.REQUISICAO_INVALIDA, "Você não pode desativar a si mesmo.");
        }
        return servico.alterar(id, dados);
    }
}
