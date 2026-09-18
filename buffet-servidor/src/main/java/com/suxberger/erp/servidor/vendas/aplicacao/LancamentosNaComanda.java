package com.suxberger.erp.servidor.vendas.aplicacao;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.catalogo.CatalogoApi;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.vendas.ItemLancado;
import com.suxberger.erp.servidor.vendas.dominio.Autor;
import com.suxberger.erp.servidor.vendas.dominio.Comanda;
import com.suxberger.erp.servidor.vendas.dominio.ComandaRepositorio;
import com.suxberger.erp.servidor.vendas.dominio.Dinheiro;
import com.suxberger.erp.servidor.vendas.dominio.ItemComanda;
import com.suxberger.erp.servidor.vendas.dominio.Peso;
import com.suxberger.erp.servidor.vendas.dominio.ProdutoParaLancamento;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso da comanda na balança e no caixa: abrir, pesar, lançar item e consultar. Conflitos de concorrência
 * aparecem aqui (a gravação é sincronizada antes de sair) e viram {@code COMANDA_ALTERADA}, que o terminal repete.
 */
@Service
@Transactional
public class LancamentosNaComanda {

    private final ComandaRepositorio comandas;
    private final CatalogoApi catalogo;
    private final AcessoApi acesso;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;
    private final Peso pesoMinimo;

    LancamentosNaComanda(
            ComandaRepositorio comandas,
            CatalogoApi catalogo,
            AcessoApi acesso,
            ApplicationEventPublisher eventos,
            Clock relogio,
            @Value("${buffet.vendas.peso-minimo-gramas:20}") int pesoMinimoGramas) {
        this.comandas = comandas;
        this.catalogo = catalogo;
        this.acesso = acesso;
        this.eventos = eventos;
        this.relogio = relogio;
        this.pesoMinimo = new Peso(pesoMinimoGramas);
    }

    public Comanda abrir(int numero) {
        if (comandas.abertaComNumero(numero).isPresent()) {
            throw jaAberta(numero);
        }
        Comanda comanda = comandas.salvar(Comanda.abrir(numero, autor(), relogio.instant()));
        try {
            comandas.sincronizar();
        } catch (DataIntegrityViolationException e) {
            throw jaAberta(numero);
        }
        eventos.publishEvent(new ComandaAlteradaInterna(comanda.getId(), numero));
        return comanda;
    }

    @Transactional(readOnly = true)
    public Comanda porId(UUID id) {
        return comandas.porId(id).orElseThrow(() -> naoEncontrada("não encontrada"));
    }

    @Transactional(readOnly = true)
    public Comanda abertaComNumero(int numero) {
        return comandas.abertaComNumero(numero).orElseThrow(() -> naoEncontrada(numero + " não está aberta"));
    }

    @Transactional(readOnly = true)
    public List<Comanda> abertas() {
        return comandas.abertas();
    }

    public Comanda lancarPesagem(UUID comandaId, UUID produtoId, int gramas) {
        return alterar(
                porId(comandaId),
                c -> c.lancarPesagem(produto(produtoId), new Peso(gramas), pesoMinimo, autor(), relogio.instant()));
    }

    public Comanda lancarItem(UUID comandaId, UUID produtoId, int quantidade) {
        return alterar(porId(comandaId), c -> c.lancarItem(produto(produtoId), quantidade, autor(), relogio.instant()));
    }

    /** Balança: abre a comanda se o número ainda não estiver aberto e lança a pesagem, numa só transação. */
    public Comanda lancarPesagemNoNumero(int numero, UUID produtoId, int gramas) {
        return alterar(
                abertaOuNova(numero),
                c -> c.lancarPesagem(produto(produtoId), new Peso(gramas), pesoMinimo, autor(), relogio.instant()));
    }

    public Comanda lancarItemNoNumero(int numero, UUID produtoId, int quantidade) {
        return alterar(
                abertaOuNova(numero), c -> c.lancarItem(produto(produtoId), quantidade, autor(), relogio.instant()));
    }

    private Comanda abertaOuNova(int numero) {
        return comandas.abertaComNumero(numero)
                .orElseGet(() -> comandas.salvar(Comanda.abrir(numero, autor(), relogio.instant())));
    }

    private Comanda alterar(Comanda comanda, Function<Comanda, ItemComanda> lancamento) {
        ItemComanda item = lancamento.apply(comanda);
        comandas.salvar(comanda);
        try {
            comandas.sincronizar();
        } catch (OptimisticLockingFailureException | DataIntegrityViolationException e) {
            // Outra operação alterou (ou abriu) a comanda ao mesmo tempo: o terminal recarrega e repete.
            throw new ErroNegocioException(
                    CodigoErro.COMANDA_ALTERADA, "A comanda " + comanda.getNumero() + " foi alterada. Tente de novo.");
        }
        eventos.publishEvent(new ItemLancado(comanda.getId(), comanda.getNumero(), item.getId()));
        eventos.publishEvent(new ComandaAlteradaInterna(comanda.getId(), comanda.getNumero()));
        return comanda;
    }

    private ProdutoParaLancamento produto(UUID produtoId) {
        return catalogo.produto(produtoId)
                .map(p -> new ProdutoParaLancamento(p.id(), p.nome(), p.tipo(), new Dinheiro(p.preco()), p.ativo()))
                .orElseThrow(() -> new ErroNegocioException(CodigoErro.PRODUTO_INVALIDO, "Produto não encontrado."));
    }

    private Autor autor() {
        return new Autor(acesso.operadorAtual().orElseThrow(), acesso.terminalAtual());
    }

    private static ErroNegocioException jaAberta(int numero) {
        return new ErroNegocioException(CodigoErro.COMANDA_JA_ABERTA, "A comanda " + numero + " já está aberta.");
    }

    private static ErroNegocioException naoEncontrada(String detalhe) {
        return new ErroNegocioException(CodigoErro.COMANDA_NAO_ENCONTRADA, "Comanda " + detalhe + ".");
    }
}
