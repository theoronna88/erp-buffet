package com.suxberger.erp.servidor.vendas.infra.web;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.vendas.AplicarDesconto;
import com.suxberger.erp.contrato.vendas.Cancelamento;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.vendas.FecharComanda;
import com.suxberger.erp.contrato.vendas.RegistrarPagamento;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.plataforma.Idempotente;
import com.suxberger.erp.servidor.vendas.aplicacao.CaixaNaComanda;
import jakarta.validation.Valid;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Caixa sobre a comanda (seção 10.5 do plano). Desconto e cancelamentos aceitam o PIN de um gerente
 * ({@code X-Autorizador-Pin}) e são auditados com quem executou e quem autorizou.
 */
@RestController
@RequestMapping("/api/v1/comandas/{id}")
class CaixaNaComandaController {

    private final CaixaNaComanda caixa;

    CaixaNaComandaController(CaixaNaComanda caixa) {
        this.caixa = caixa;
    }

    @PostMapping("/pagamentos")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotente
    @ExigePermissao({Permissao.OPERAR_CAIXA, Permissao.FECHAR_COMANDA})
    Comanda pagar(@PathVariable UUID id, @Valid @RequestBody RegistrarPagamento pagamento) {
        return MapeadorDeComanda.paraDto(caixa.registrarPagamento(id, pagamento.forma(), pagamento.valor()));
    }

    @DeleteMapping("/pagamentos/{pagamentoId}")
    @ExigePermissao({Permissao.OPERAR_CAIXA, Permissao.FECHAR_COMANDA})
    Comanda removerPagamento(@PathVariable UUID id, @PathVariable UUID pagamentoId) {
        return MapeadorDeComanda.paraDto(caixa.removerPagamento(id, pagamentoId));
    }

    @PostMapping("/desconto")
    @ExigePermissao(value = Permissao.DAR_DESCONTO, permiteAutorizacao = true)
    Comanda desconto(@PathVariable UUID id, @Valid @RequestBody AplicarDesconto desconto) {
        return MapeadorDeComanda.paraDto(caixa.aplicarDesconto(id, desconto.valor(), desconto.motivo()));
    }

    @PostMapping("/itens/{itemId}/cancelamento")
    @ExigePermissao(value = Permissao.CANCELAR_ITEM, permiteAutorizacao = true)
    Comanda cancelarItem(
            @PathVariable UUID id, @PathVariable UUID itemId, @Valid @RequestBody Cancelamento cancelamento) {
        return MapeadorDeComanda.paraDto(caixa.cancelarItem(id, itemId, cancelamento.motivo()));
    }

    @PostMapping("/fechamento")
    @Idempotente
    @ExigePermissao(Permissao.FECHAR_COMANDA)
    Comanda fechar(@PathVariable UUID id, @Valid @RequestBody FecharComanda fechamento) {
        return MapeadorDeComanda.paraDto(caixa.fechar(
                id,
                Optional.ofNullable(fechamento.documentoConsumidor()),
                Optional.ofNullable(fechamento.tipoDocumentoFiscal())));
    }

    /** Invariante 8: reabre a comanda fechada nesta sessão de caixa, com autorização de gerente. */
    @PostMapping("/reabertura")
    @Idempotente
    @ExigePermissao(value = Permissao.REABRIR_COMANDA, permiteAutorizacao = true)
    Comanda reabrir(@PathVariable UUID id, @Valid @RequestBody Cancelamento reabertura) {
        return MapeadorDeComanda.paraDto(caixa.reabrir(id, reabertura.motivo()));
    }

    @PostMapping("/cancelamento")
    @ExigePermissao(value = Permissao.CANCELAR_COMANDA, permiteAutorizacao = true)
    Comanda cancelar(@PathVariable UUID id, @Valid @RequestBody Cancelamento cancelamento) {
        return MapeadorDeComanda.paraDto(caixa.cancelar(id, cancelamento.motivo()));
    }
}
