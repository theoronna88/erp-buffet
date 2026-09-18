package com.suxberger.erp.servidor.acesso.impressora;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/impressoras")
@ExigePermissao(Permissao.CONFIGURAR_TERMINAIS)
class ImpressoraController {

    private final ImpressoraService servico;

    ImpressoraController(ImpressoraService servico) {
        this.servico = servico;
    }

    /** @param utilizaveisPor só as impressoras que este terminal pode usar */
    @GetMapping
    List<Impressora> listar(@RequestParam Optional<UUID> utilizaveisPor) {
        return servico.listar(utilizaveisPor);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Impressora criar(@Valid @RequestBody SalvarImpressora dados) {
        return servico.criar(dados);
    }

    @PutMapping("/{id}")
    Impressora alterar(@PathVariable UUID id, @Valid @RequestBody SalvarImpressora dados) {
        return servico.alterar(id, dados);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@PathVariable UUID id) {
        servico.excluir(id);
    }
}
