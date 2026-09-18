package com.suxberger.erp.servidor.vendas.infra.web;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.vendas.AbrirComanda;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.ComandaResumo;
import com.suxberger.erp.contrato.vendas.LancarItem;
import com.suxberger.erp.contrato.vendas.LancarPesagem;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.plataforma.Idempotente;
import com.suxberger.erp.servidor.vendas.aplicacao.CaixaNaComanda;
import com.suxberger.erp.servidor.vendas.aplicacao.LancamentosNaComanda;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Comandas na balança e no caixa (seção 10.5 do plano). Toda resposta traz a comanda inteira, já recalculada. */
@RestController
@RequestMapping("/api/v1/comandas")
@ExigePermissao({Permissao.OPERAR_BALANCA, Permissao.LANCAR_ITEM, Permissao.OPERAR_CAIXA})
class ComandaController {

    private final LancamentosNaComanda lancamentos;
    private final CaixaNaComanda caixa;

    ComandaController(LancamentosNaComanda lancamentos, CaixaNaComanda caixa) {
        this.lancamentos = lancamentos;
        this.caixa = caixa;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Comanda abrir(@Valid @RequestBody AbrirComanda pedido) {
        return MapeadorDeComanda.paraDto(lancamentos.abrir(pedido.numero()));
    }

    @GetMapping("/abertas")
    List<ComandaResumo> abertas() {
        return lancamentos.abertas().stream().map(MapeadorDeComanda::resumo).toList();
    }

    /** Comandas fechadas na sessão de caixa aberta deste terminal: as que podem ser reabertas. */
    @GetMapping("/fechadas-nesta-sessao")
    @ExigePermissao(Permissao.OPERAR_CAIXA)
    List<ComandaResumo> fechadasNestaSessao() {
        return caixa.fechadasNestaSessao().stream()
                .map(MapeadorDeComanda::resumo)
                .toList();
    }

    @GetMapping("/por-numero/{numero}")
    Comanda porNumero(@PathVariable int numero) {
        return MapeadorDeComanda.paraDto(lancamentos.abertaComNumero(numero));
    }

    @GetMapping("/{id}")
    Comanda porId(@PathVariable UUID id) {
        return MapeadorDeComanda.paraDto(lancamentos.porId(id));
    }

    @PostMapping("/{id}/pesagens")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    @ExigePermissao(Permissao.OPERAR_BALANCA)
    Comanda pesar(@PathVariable UUID id, @Valid @RequestBody LancarPesagem pesagem) {
        return MapeadorDeComanda.paraDto(lancamentos.lancarPesagem(id, pesagem.produtoId(), pesagem.pesoGramas()));
    }

    @PostMapping("/{id}/itens")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    @ExigePermissao(Permissao.LANCAR_ITEM)
    Comanda lancarItem(@PathVariable UUID id, @Valid @RequestBody LancarItem item) {
        return MapeadorDeComanda.paraDto(lancamentos.lancarItem(id, item.produtoId(), item.quantidade()));
    }

    /** Conveniência da balança: abre a comanda se preciso e lança a pesagem numa só transação. */
    @PostMapping("/por-numero/{numero}/pesagens")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    @ExigePermissao(Permissao.OPERAR_BALANCA)
    Comanda pesarNoNumero(@PathVariable int numero, @Valid @RequestBody LancarPesagem pesagem) {
        return MapeadorDeComanda.paraDto(
                lancamentos.lancarPesagemNoNumero(numero, pesagem.produtoId(), pesagem.pesoGramas()));
    }

    @PostMapping("/por-numero/{numero}/itens")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    @ExigePermissao(Permissao.LANCAR_ITEM)
    Comanda lancarItemNoNumero(@PathVariable int numero, @Valid @RequestBody LancarItem item) {
        return MapeadorDeComanda.paraDto(lancamentos.lancarItemNoNumero(numero, item.produtoId(), item.quantidade()));
    }
}
