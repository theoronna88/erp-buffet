package com.suxberger.erp.terminal.telas.comum;

import com.suxberger.erp.terminal.navegacao.Tela;
import javafx.scene.Node;
import javafx.scene.control.Label;

/** Módulo ainda não implementado nesta fase. */
public class TelaEmConstrucao implements Tela {

    private final Label rotulo;

    public TelaEmConstrucao(String titulo) {
        rotulo = new Label(titulo + ": em construção.");
        rotulo.getStyleClass().add("mensagem-central");
    }

    @Override
    public Node raiz() {
        return rotulo;
    }
}
