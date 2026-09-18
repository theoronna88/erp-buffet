package com.suxberger.erp.terminal.navegacao;

import com.suxberger.erp.contrato.acesso.Sessao;
import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.terminal.sessao.ServicoDeSessao;
import com.suxberger.erp.terminal.sessao.SessaoOperador;
import com.suxberger.erp.terminal.telas.login.LoginViewModel;
import com.suxberger.erp.terminal.telas.login.TelaLogin;
import com.suxberger.erp.terminal.telas.menu.MenuViewModel;
import com.suxberger.erp.terminal.telas.menu.TelaMenu;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.util.Optional;
import java.util.function.Function;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fluxo entre as telas: login, menu montado pelas permissões, módulos, troca rápida de operador e bloqueio por
 * inatividade (sem perder a tela atual), e recarga depois de reconectar.
 */
public class Navegador {

    private static final Logger log = LoggerFactory.getLogger(Navegador.class);

    private final JanelaPrincipal janela;
    private final SessaoOperador sessao;
    private final ServicoDeSessao servicoDeSessao;
    private final Tarefas tarefas;
    private final Function<Modulo, Tela> fabrica;
    private final TratamentoDeErros erros;

    private TelaInicial telaInicial = TelaInicial.MENU;
    private Modulo moduloAtual;
    private Tela telaAtual;

    public Navegador(
            JanelaPrincipal janela,
            SessaoOperador sessao,
            ServicoDeSessao servicoDeSessao,
            Tarefas tarefas,
            Function<Modulo, Tela> fabrica,
            Runnable voltarAoPareamento) {
        this.janela = janela;
        this.sessao = sessao;
        this.servicoDeSessao = servicoDeSessao;
        this.tarefas = tarefas;
        this.fabrica = fabrica;
        this.erros = new TratamentoDeErros(voltarAoPareamento, this::sessaoEncerrada);
        sessao.bloqueadaProperty().addListener((obs, antes, agora) -> {
            if (agora) {
                mostrarLoginPorCima("Terminal bloqueado por inatividade. Digite o PIN.", false);
            }
        });
    }

    /** Tratamento de erros para as telas: sessão encerrada volta ao login, terminal revogado ao pareamento. */
    public TratamentoDeErros erros() {
        return erros;
    }

    public void definirTelaInicial(TelaInicial telaInicial) {
        this.telaInicial = telaInicial;
    }

    public Optional<Modulo> moduloAtual() {
        return Optional.ofNullable(moduloAtual);
    }

    public void mostrarLogin() {
        trocarTela(null, new TelaLoginComoTela(new TelaLogin(novoLogin(), "Digite seu PIN")));
        janela.removerCamada(JanelaPrincipal.CAMADA_LOGIN);
        atualizarBarra();
    }

    /** Troca rápida de operador: o login aparece por cima; cancelar volta à tela. */
    public void trocarOperador() {
        mostrarLoginPorCima("Troca de operador: digite o PIN de quem vai usar o terminal.", true);
    }

    public void sair() {
        tarefas.executar(servicoDeSessao::sair, () -> {}, erro -> log.debug("Falha ao encerrar sessão", erro));
        sessao.encerrar();
        mostrarLogin();
    }

    public void menu() {
        trocarTela(
                null,
                new TelaMenu(
                        MenuViewModel.modulosPara(
                                sessao.atual().map(Sessao::permissoes).orElseThrow()),
                        this::abrir));
    }

    public void abrir(Modulo modulo) {
        if (!sessao.atual().map(s -> modulo.liberadoPara(s.permissoes())).orElse(false)) {
            menu();
            return;
        }
        trocarTela(modulo, fabrica.apply(modulo));
    }

    /** Sessão encerrada no servidor (expirou, operador desativado): volta ao login. */
    public void sessaoEncerrada() {
        if (sessao.logado()) {
            sessao.encerrar();
            mostrarLogin();
        }
    }

    /** Depois de (re)conectar: confere a sessão no servidor e recarrega a tela atual. */
    public void recarregar() {
        if (!sessao.logado()) {
            if (telaAtual == null) {
                mostrarLogin();
            }
            return;
        }
        tarefas.executar(
                servicoDeSessao::atual,
                conferida -> {
                    sessao.atualizar(conferida);
                    atualizarBarra();
                    if (moduloAtual != null && !moduloAtual.liberadoPara(conferida.permissoes())) {
                        menu();
                    } else if (telaAtual != null) {
                        telaAtual.recarregar();
                    }
                },
                erro -> erros.tratar(erro));
    }

    private void entrou(Sessao nova) {
        janela.removerCamada(JanelaPrincipal.CAMADA_LOGIN);
        atualizarBarra();
        if (moduloAtual != null && moduloAtual.liberadoPara(nova.permissoes())) {
            telaAtual.recarregar();
            return;
        }
        MenuViewModel.destinoAposLogin(nova.permissoes(), telaInicial).ifPresentOrElse(this::abrir, this::menu);
    }

    private void mostrarLoginPorCima(String titulo, boolean podeCancelar) {
        VBox conteudo = new VBox(new TelaLogin(novoLogin(), titulo));
        conteudo.setAlignment(Pos.CENTER);
        if (podeCancelar) {
            Button cancelar = new Button("Cancelar");
            cancelar.setOnAction(e -> janela.removerCamada(JanelaPrincipal.CAMADA_LOGIN));
            conteudo.getChildren().add(cancelar);
        }
        StackPane camada = new StackPane(conteudo);
        camada.getStyleClass().add("camada-login");
        janela.mostrarCamada(JanelaPrincipal.CAMADA_LOGIN, camada);
    }

    private LoginViewModel novoLogin() {
        return new LoginViewModel(servicoDeSessao, sessao, tarefas, TratamentoDeErros.soMensagens(), this::entrou);
    }

    private void trocarTela(Modulo modulo, Tela tela) {
        if (telaAtual != null) {
            telaAtual.aoSair();
        }
        moduloAtual = modulo;
        telaAtual = tela;
        janela.mostrar(tela.raiz());
    }

    private void atualizarBarra() {
        janela.mostrarOperador(
                sessao.atual().map(s -> s.operador().nome()).orElse(null),
                this::menu,
                this::trocarOperador,
                this::sair);
    }

    /** Adapta a tela de login ao contrato de {@link Tela}. */
    private record TelaLoginComoTela(TelaLogin login) implements Tela {
        @Override
        public javafx.scene.Node raiz() {
            return login;
        }
    }
}
