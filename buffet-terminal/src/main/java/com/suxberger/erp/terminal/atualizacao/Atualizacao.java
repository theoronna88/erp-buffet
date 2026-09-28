package com.suxberger.erp.terminal.atualizacao;

import com.suxberger.erp.contrato.api.VersaoDoSistema;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Terminal com versão incompatível com a do servidor: baixa o instalador publicado no servidor, executa e fecha o
 * aplicativo (o instalador substitui a versão e o técnico, ou o próprio instalador, abre de novo). Sem instalador no
 * servidor, pede ao técnico.
 */
public class Atualizacao {

    private static final Logger log = LoggerFactory.getLogger(Atualizacao.class);

    /** Baixa o instalador do servidor para um arquivo local. */
    public interface Baixador {
        Path baixar(String nomeDoArquivo) throws Exception;
    }

    /** Executa o instalador e encerra o aplicativo. */
    public interface Execucao {
        void executarEFechar(Path instalador) throws Exception;
    }

    private final String versaoDoTerminal;
    private final Baixador baixador;
    private final Execucao execucao;
    private final boolean podeInstalar;
    private final java.util.function.Consumer<Runnable> naTela;
    private final AtomicBoolean emAndamento = new AtomicBoolean();
    private final StringProperty mensagem = new SimpleStringProperty("");

    /**
     * @param podeInstalar o instalador é um {@code .exe} do Windows; fora dele só avisa
     * @param naTela executa na thread do JavaFX
     */
    public Atualizacao(
            String versaoDoTerminal,
            Baixador baixador,
            Execucao execucao,
            boolean podeInstalar,
            java.util.function.Consumer<Runnable> naTela) {
        this.versaoDoTerminal = versaoDoTerminal;
        this.baixador = baixador;
        this.execucao = execucao;
        this.podeInstalar = podeInstalar;
        this.naTela = naTela;
    }

    /** Chamado pela reconexão (fora da thread do JavaFX). Só a primeira chamada baixa e instala. */
    public void necessaria(VersaoDoSistema servidor) {
        if (servidor.instaladorDoTerminal() == null || !podeInstalar) {
            avisar("Este terminal (versão " + versaoDoTerminal + ") precisa ser atualizado para a versão "
                    + servidor.servidor() + " do servidor. Chame o técnico.");
            return;
        }
        instalar(servidor, true);
    }

    /**
     * Chamado pela reconexão quando o terminal é compatível, mas o servidor tem um instalador mais novo. Sem instalador
     * ou fora do Windows, não faz nada; se falhar, o terminal segue na versão atual.
     */
    public void disponivel(VersaoDoSistema servidor) {
        if (servidor.instaladorDoTerminal() == null || !podeInstalar) {
            return;
        }
        instalar(servidor, false);
    }

    private void instalar(VersaoDoSistema servidor, boolean obrigatoria) {
        if (!emAndamento.compareAndSet(false, true)) {
            return;
        }
        avisar("Atualizando este terminal da versão " + versaoDoTerminal + " para a " + servidor.versaoDoInstalador()
                + ". Baixando o instalador do servidor…");
        try {
            Path instalador = baixador.baixar(servidor.instaladorDoTerminal());
            avisar("Instalando a versão " + servidor.versaoDoInstalador() + ". O aplicativo fecha e abre de novo.");
            execucao.executarEFechar(instalador);
        } catch (Exception e) {
            log.warn("Atualização automática falhou", e);
            emAndamento.set(false);
            avisar(obrigatoria ? "A atualização automática falhou (" + e.getMessage() + "). Chame o técnico." : "");
        }
    }

    private void avisar(String texto) {
        naTela.accept(() -> mensagem.set(texto));
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }
}
