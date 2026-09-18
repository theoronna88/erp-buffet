package com.suxberger.erp.terminal.sessao;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.Sessao;
import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;

/**
 * Operador logado neste terminal, só em memória. As permissões decidem o menu (decisão D15); o servidor as confere
 * de novo em toda requisição.
 */
public class SessaoOperador {

    private final ReadOnlyObjectWrapper<Sessao> atual = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyBooleanWrapper bloqueada = new ReadOnlyBooleanWrapper();
    private volatile String token;

    public ReadOnlyObjectProperty<Sessao> atualProperty() {
        return atual.getReadOnlyProperty();
    }

    public ReadOnlyBooleanProperty bloqueadaProperty() {
        return bloqueada.getReadOnlyProperty();
    }

    public Optional<Sessao> atual() {
        return Optional.ofNullable(atual.get());
    }

    /** Token para o cabeçalho {@code Authorization}; lido fora da thread do JavaFX. */
    public Optional<String> token() {
        return Optional.ofNullable(token);
    }

    public boolean logado() {
        return atual.get() != null;
    }

    public boolean tem(Permissao permissao) {
        return atual().map(s -> s.permissoes().contains(permissao)).orElse(false);
    }

    public boolean temAlguma(Collection<Permissao> permissoes) {
        return atual().map(s -> !Collections.disjoint(s.permissoes(), permissoes))
                .orElse(false);
    }

    public void iniciar(Sessao sessao) {
        token = sessao.token();
        atual.set(sessao);
        bloqueada.set(false);
    }

    /** Atualiza operador e permissões conferidos no servidor, mantendo o token atual. */
    public void atualizar(Sessao conferida) {
        if (logado()) {
            atual.set(new Sessao(null, conferida.expiraEm(), conferida.operador(), conferida.permissoes()));
        }
    }

    public void desbloquear() {
        bloqueada.set(false);
    }

    public void encerrar() {
        token = null;
        atual.set(null);
        bloqueada.set(false);
    }

    /** Bloqueio por inatividade: a tela fica por trás do login, sem ser perdida. */
    public void bloquear() {
        if (logado()) {
            bloqueada.set(true);
        }
    }
}
