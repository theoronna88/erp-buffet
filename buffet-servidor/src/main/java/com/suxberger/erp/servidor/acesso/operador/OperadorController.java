package com.suxberger.erp.servidor.acesso.operador;

import com.suxberger.erp.contrato.acesso.Operador;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.SalvarOperador;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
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

    OperadorController(OperadorService servico) {
        this.servico = servico;
    }

    @GetMapping
    List<Operador> listar() {
        return servico.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Operador criar(@Valid @RequestBody SalvarOperador dados) {
        return servico.criar(dados);
    }

    @PutMapping("/{id}")
    Operador alterar(@PathVariable UUID id, @Valid @RequestBody SalvarOperador dados) {
        return servico.alterar(id, dados);
    }
}
