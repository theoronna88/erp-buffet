package com.suxberger.erp.servidor.acesso.papel;

import com.suxberger.erp.contrato.acesso.Papel;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.SalvarPapel;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/papeis")
class PapelController {

    private final PapelService servico;
    private final LimiteDeDelegacao limite;

    PapelController(PapelService servico, LimiteDeDelegacao limite) {
        this.servico = servico;
        this.limite = limite;
    }

    @GetMapping
    @ExigePermissao({Permissao.GERENCIAR_PAPEIS, Permissao.GERENCIAR_OPERADORES})
    List<Papel> listar() {
        return servico.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @ExigePermissao(Permissao.GERENCIAR_PAPEIS)
    Papel criar(@Valid @RequestBody SalvarPapel dados) {
        limite.exigirPodeConceder(dados.permissoes());
        return servico.criar(dados);
    }

    @PutMapping("/{id}")
    @ExigePermissao(Permissao.GERENCIAR_PAPEIS)
    Papel alterar(@PathVariable UUID id, @Valid @RequestBody SalvarPapel dados) {
        limite.exigirPodeAtribuir(Set.of(id));
        limite.exigirPodeConceder(dados.permissoes());
        return servico.alterar(id, dados);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ExigePermissao(Permissao.GERENCIAR_PAPEIS)
    void excluir(@PathVariable UUID id) {
        limite.exigirPodeAtribuir(Set.of(id));
        servico.excluir(id);
    }
}
