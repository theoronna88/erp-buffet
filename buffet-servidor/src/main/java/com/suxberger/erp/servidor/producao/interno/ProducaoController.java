package com.suxberger.erp.servidor.producao.interno;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.producao.LancamentoProducao;
import com.suxberger.erp.contrato.producao.Preparacao;
import com.suxberger.erp.contrato.producao.ProducaoDoDia;
import com.suxberger.erp.contrato.producao.RegistrarProducao;
import com.suxberger.erp.contrato.producao.RegistrarSobra;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.contrato.producao.Sobra;
import com.suxberger.erp.contrato.vendas.Cancelamento;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.plataforma.Idempotente;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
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
@RequestMapping("/api/v1/producao")
class ProducaoController {

    private final FichasTecnicas fichas;
    private final DiaDeProducao dia;

    ProducaoController(FichasTecnicas fichas, DiaDeProducao dia) {
        this.fichas = fichas;
        this.dia = dia;
    }

    /** Produção e sobras do dia (hoje, no fuso do restaurante, se a data não vier). */
    @GetMapping("/dia")
    @ExigePermissao({Permissao.REGISTRAR_PRODUCAO, Permissao.GERENCIAR_ESTOQUE})
    ProducaoDoDia dia(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return dia.dia(data == null ? dia.hoje() : data);
    }

    @PostMapping("/lancamentos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    @ExigePermissao(Permissao.REGISTRAR_PRODUCAO)
    LancamentoProducao produzir(@Valid @RequestBody RegistrarProducao pedido) {
        return dia.produzir(pedido);
    }

    /** Lançamento errado: cancelado com motivo e autorização da gerência; os insumos voltam ao estoque. */
    @PostMapping("/lancamentos/{id}/cancelamento")
    @ExigePermissao(value = Permissao.GERENCIAR_ESTOQUE, permiteAutorizacao = true)
    LancamentoProducao cancelar(@PathVariable UUID id, @Valid @RequestBody Cancelamento cancelamento) {
        return dia.cancelar(id, cancelamento.motivo());
    }

    @PostMapping("/sobras")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    @ExigePermissao(Permissao.REGISTRAR_PRODUCAO)
    Sobra sobra(@Valid @RequestBody RegistrarSobra pedido) {
        return dia.sobra(pedido);
    }

    @DeleteMapping("/sobras/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ExigePermissao(Permissao.REGISTRAR_PRODUCAO)
    void excluirSobra(@PathVariable UUID id) {
        dia.excluirSobra(id);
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
