package com.suxberger.erp.servidor.estoque.interno;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.estoque.Insumo;
import com.suxberger.erp.contrato.estoque.MovimentoEstoque;
import com.suxberger.erp.contrato.estoque.RegistrarEntrada;
import com.suxberger.erp.contrato.estoque.RegistrarInventario;
import com.suxberger.erp.contrato.estoque.SalvarInsumo;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.plataforma.Idempotente;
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

@RestController
@RequestMapping("/api/v1/estoque")
@ExigePermissao(Permissao.GERENCIAR_ESTOQUE)
class EstoqueController {

    private final EstoqueService estoque;

    EstoqueController(EstoqueService estoque) {
        this.estoque = estoque;
    }

    /** Lista também para a cozinha, que monta a produção com base nos insumos. */
    @GetMapping("/insumos")
    @ExigePermissao({Permissao.GERENCIAR_ESTOQUE, Permissao.REGISTRAR_PRODUCAO})
    List<Insumo> insumos() {
        return estoque.listar();
    }

    @PostMapping("/insumos")
    @ResponseStatus(HttpStatus.CREATED)
    Insumo criar(@Valid @RequestBody SalvarInsumo dados) {
        return estoque.criar(dados);
    }

    @PutMapping("/insumos/{id}")
    Insumo alterar(@PathVariable UUID id, @Valid @RequestBody SalvarInsumo dados) {
        return estoque.alterar(id, dados);
    }

    @GetMapping("/insumos/{id}/movimentos")
    List<MovimentoEstoque> movimentos(@PathVariable UUID id, @RequestParam(defaultValue = "100") int limite) {
        return estoque.extrato(id, limite);
    }

    @PostMapping("/entradas")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    Insumo entrada(@Valid @RequestBody RegistrarEntrada entrada) {
        return estoque.entrada(entrada);
    }

    @PostMapping("/inventarios")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    Insumo inventario(@Valid @RequestBody RegistrarInventario contagem) {
        return estoque.inventario(contagem);
    }
}
