package com.suxberger.erp.servidor.vendas.dominio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Repositório do agregado (a implementação JPA fica em {@code infra.persistencia}). */
public interface ComandaRepositorio {

    Comanda salvar(Comanda comanda);

    Optional<Comanda> porId(UUID id);

    Optional<Comanda> abertaComNumero(int numero);

    List<Comanda> abertas();

    /** Comandas abertas com algum pagamento lançado nesta sessão de caixa (dinheiro que ficaria fora do caixa). */
    List<Comanda> abertasComPagamentoNaSessao(UUID sessaoCaixa);

    /** Comandas fechadas na sessão de caixa (as que ainda podem ser reabertas), da mais recente à mais antiga. */
    List<Comanda> fechadasNaSessao(UUID sessaoCaixa);

    /**
     * Grava agora as alterações pendentes. Conflitos (versão, número já aberto) aparecem aqui, dentro do caso de
     * uso, em vez de só no commit.
     */
    void sincronizar();
}
