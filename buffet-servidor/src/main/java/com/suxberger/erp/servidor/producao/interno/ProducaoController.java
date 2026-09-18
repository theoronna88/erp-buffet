package com.suxberger.erp.servidor.producao.interno;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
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
@RequestMapping("/api/v1/producao")
class ProducaoController {

    private final FichasTecnicas fichas;

    ProducaoController(FichasTecnicas fichas) {
        this.fichas = fichas;
    }

    @GetMapping("/preparacoes")
    @ExigePermissao({Permissao.GERENCIAR_ESTOQUE, Permissao.REGISTRAR_PRODUCAO})
    List<Preparacao> preparacoes() {
        return fichas.listar();
    }

    @PostMapping("/preparacoes")
    @ResponseStatus(HttpStatus.CREATED)
    @ExigePermissao(Permissao.GERENCIAR_ESTOQUE)
    Preparacao criar(@Valid @RequestBody SalvarPreparacao dados) {
        return fichas.criar(dados);
    }

    @PutMapping("/preparacoes/{id}")
    @ExigePermissao(Permissao.GERENCIAR_ESTOQUE)
    Preparacao alterar(@PathVariable UUID id, @Valid @RequestBody SalvarPreparacao dados) {
        return fichas.alterar(id, dados);
    }
}
