package com.suxberger.erp.servidor.catalogo.interno;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.catalogo.Categoria;
import com.suxberger.erp.contrato.catalogo.Produto;
import com.suxberger.erp.contrato.catalogo.SalvarCategoria;
import com.suxberger.erp.contrato.catalogo.SalvarProduto;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Leitura para qualquer operador logado (balança e caixa usam os produtos); escrita exige GERENCIAR_CADASTROS. */
@RestController
@RequestMapping("/api/v1")
class CatalogoController {

    private final CatalogoService servico;

    CatalogoController(CatalogoService servico) {
        this.servico = servico;
    }

    @GetMapping("/categorias")
    List<Categoria> categorias() {
        return servico.categorias();
    }

    @PostMapping("/categorias")
    @ResponseStatus(HttpStatus.CREATED)
    @ExigePermissao(Permissao.GERENCIAR_CADASTROS)
    Categoria criarCategoria(@Valid @RequestBody SalvarCategoria dados) {
        return servico.criarCategoria(dados);
    }

    @PutMapping("/categorias/{id}")
    @ExigePermissao(Permissao.GERENCIAR_CADASTROS)
    Categoria alterarCategoria(@PathVariable UUID id, @Valid @RequestBody SalvarCategoria dados) {
        return servico.alterarCategoria(id, dados);
    }

    @GetMapping("/produtos")
    List<Produto> produtos(@RequestParam(defaultValue = "false") boolean ativos) {
        return servico.produtos(ativos);
    }

    @PostMapping("/produtos")
    @ResponseStatus(HttpStatus.CREATED)
    @ExigePermissao(Permissao.GERENCIAR_CADASTROS)
    Produto criarProduto(@Valid @RequestBody SalvarProduto dados) {
        return servico.criarProduto(dados);
    }

    @PutMapping("/produtos/{id}")
    @ExigePermissao(Permissao.GERENCIAR_CADASTROS)
    Produto alterarProduto(@PathVariable UUID id, @Valid @RequestBody SalvarProduto dados) {
        return servico.alterarProduto(id, dados);
    }
}
