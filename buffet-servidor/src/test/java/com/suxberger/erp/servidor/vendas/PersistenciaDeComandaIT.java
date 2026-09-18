package com.suxberger.erp.servidor.vendas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.catalogo.TipoProduto;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import com.suxberger.erp.servidor.vendas.dominio.Autor;
import com.suxberger.erp.servidor.vendas.dominio.Comanda;
import com.suxberger.erp.servidor.vendas.dominio.ComandaRepositorio;
import com.suxberger.erp.servidor.vendas.dominio.Dinheiro;
import com.suxberger.erp.servidor.vendas.dominio.Peso;
import com.suxberger.erp.servidor.vendas.dominio.ProdutoParaLancamento;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

@TesteDeIntegracao
class PersistenciaDeComandaIT {

    static final Autor AUTOR = new Autor(UUID.randomUUID(), UUID.randomUUID());
    static final ProdutoParaLancamento BUFFET = new ProdutoParaLancamento(
            UUID.randomUUID(), "Buffet por quilo", TipoProduto.POR_QUILO, Dinheiro.de("69.90"), true);

    @Autowired
    private ComandaRepositorio comandas;

    @Autowired
    private TransactionTemplate transacao;

    @Test
    void gravaELeAComandaComOsItensEValores() {
        int numero = numeroLivre();
        UUID id = transacao.execute(status -> {
            Comanda comanda = Comanda.abrir(numero, AUTOR, Instant.now());
            comanda.lancarPesagem(BUFFET, new Peso(520), new Peso(20), AUTOR, Instant.now());
            return comandas.salvar(comanda).getId();
        });

        Comanda lida = transacao.execute(status -> comandas.porId(id).orElseThrow());

        assertThat(lida.getNumero()).isEqualTo(numero);
        assertThat(lida.getItens()).singleElement().satisfies(item -> {
            assertThat(item.getPeso()).contains(new Peso(520));
            assertThat(item.getValorTotal()).isEqualTo(Dinheiro.de("36.35"));
        });
        Optional<Comanda> aberta = transacao.execute(s -> comandas.abertaComNumero(numero));
        assertThat(aberta).isPresent();
    }

    @Test
    void doisNumerosIguaisAbertosAoMesmoTempoSaoRecusadosPeloBanco() {
        int numero = numeroLivre();
        transacao.executeWithoutResult(s -> comandas.salvar(Comanda.abrir(numero, AUTOR, Instant.now())));

        assertThatThrownBy(() -> transacao.executeWithoutResult(s -> {
                    comandas.salvar(Comanda.abrir(numero, AUTOR, Instant.now()));
                    comandas.sincronizar();
                }))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void alteracoesConcorrentesNaMesmaComandaGeramConflitoDeVersao() {
        UUID id = transacao.execute(s -> comandas.salvar(Comanda.abrir(numeroLivre(), AUTOR, Instant.now()))
                .getId());
        Comanda primeira = transacao.execute(s -> comandas.porId(id).orElseThrow());
        Comanda segunda = transacao.execute(s -> comandas.porId(id).orElseThrow());

        transacao.executeWithoutResult(s -> {
            primeira.lancarPesagem(BUFFET, new Peso(300), new Peso(20), AUTOR, Instant.now());
            comandas.salvar(primeira);
        });

        assertThatThrownBy(() -> transacao.executeWithoutResult(s -> {
                    segunda.lancarPesagem(BUFFET, new Peso(400), new Peso(20), AUTOR, Instant.now());
                    comandas.salvar(segunda);
                    comandas.sincronizar();
                }))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    /** Números altos e aleatórios para não colidir com outros testes no mesmo banco. */
    static int numeroLivre() {
        return ThreadLocalRandom.current().nextInt(50_000, 99_999);
    }
}
