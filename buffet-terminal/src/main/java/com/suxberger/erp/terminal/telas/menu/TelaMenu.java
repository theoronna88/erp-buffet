package com.suxberger.erp.terminal.telas.menu;

import com.suxberger.erp.terminal.navegacao.Modulo;
import com.suxberger.erp.terminal.navegacao.Tela;
import java.util.List;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

/** Blocos grandes, um por módulo liberado ao operador. */
public class TelaMenu implements Tela {

    private final FlowPane blocos = new FlowPane();

    public TelaMenu(List<Modulo> modulos, Consumer<Modulo> aoEscolher) {
        blocos.getStyleClass().add("menu-principal");
        blocos.setAlignment(Pos.CENTER);
        if (modulos.isEmpty()) {
            blocos.getChildren().add(new Label("Nenhum módulo liberado para este operador. Fale com a gerência."));
        }
        for (Modulo modulo : modulos) {
            Button bloco = new Button(modulo.titulo());
            bloco.getStyleClass().add("bloco-menu");
            bloco.setOnAction(e -> aoEscolher.accept(modulo));
            blocos.getChildren().add(bloco);
        }
    }

    @Override
    public Node raiz() {
        return blocos;
    }
}
