package com.suxberger.erp.terminal.telas.comum;

import com.suxberger.erp.terminal.conexao.EstadoConexao;
import com.suxberger.erp.terminal.conexao.MonitorConexao;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;

/** Camada bloqueante mostrada enquanto o servidor não responde (seção 5.4 do plano). */
public class TelaReconexao extends VBox {

    public TelaReconexao(MonitorConexao monitor) {
        Label titulo = new Label();
        titulo.getStyleClass().add("titulo");
        titulo.textProperty()
                .bind(Bindings.when(monitor.estadoProperty().isEqualTo(EstadoConexao.CONECTANDO))
                        .then("Conectando ao servidor…")
                        .otherwise("Servidor indisponível — reconectando…"));

        Label detalhe = new Label();
        detalhe.getStyleClass().add("detalhe");
        detalhe.textProperty()
                .bind(Bindings.when(monitor.tentativasFalhasProperty().greaterThan(0))
                        .then(Bindings.concat(
                                "Tentativas sem resposta: ",
                                monitor.tentativasFalhasProperty().asString(),
                                ". Não é preciso fechar o aplicativo."))
                        .otherwise("Aguarde."));

        ProgressIndicator progresso = new ProgressIndicator();
        progresso.setMaxSize(64, 64);

        getChildren().addAll(progresso, titulo, detalhe);
        setAlignment(Pos.CENTER);
        setSpacing(24);
        getStyleClass().add("bloqueio");
    }
}
