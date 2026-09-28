package com.suxberger.erp.terminal;

import com.suxberger.erp.contrato.acesso.ConfiguracaoDoTerminal;
import com.suxberger.erp.contrato.api.Cabecalhos;
import com.suxberger.erp.contrato.financeiro.ConferenciaCaixa;
import com.suxberger.erp.contrato.hardware.HardwareDetectado;
import com.suxberger.erp.contrato.hardware.ResultadoTesteHardware;
import com.suxberger.erp.contrato.vendas.Comanda;
import com.suxberger.erp.contrato.ws.CaixaFechamentoDecidido;
import com.suxberger.erp.contrato.ws.ComandaAlterada;
import com.suxberger.erp.contrato.ws.MensagemWs;
import com.suxberger.erp.contrato.ws.SessaoEncerrada;
import com.suxberger.erp.contrato.ws.TesteHardwareSolicitado;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import com.suxberger.erp.hardware.descoberta.DescobertaHardware;
import com.suxberger.erp.hardware.descoberta.DescobertaHardwareReal;
import com.suxberger.erp.hardware.descoberta.HardwareEncontrado;
import com.suxberger.erp.hardware.impressao.DocumentoImpressao;
import com.suxberger.erp.terminal.api.ClienteApi;
import com.suxberger.erp.terminal.api.ClienteWs;
import com.suxberger.erp.terminal.atualizacao.Atualizacao;
import com.suxberger.erp.terminal.conexao.ConectorServidor;
import com.suxberger.erp.terminal.conexao.EstadoConexao;
import com.suxberger.erp.terminal.conexao.MonitorConexao;
import com.suxberger.erp.terminal.conexao.Repetidor;
import com.suxberger.erp.terminal.config.ArquivoDeConfiguracao;
import com.suxberger.erp.terminal.config.ConfiguracaoTerminal;
import com.suxberger.erp.terminal.hardware.ExecutorDeTestes;
import com.suxberger.erp.terminal.hardware.FabricaPadrao;
import com.suxberger.erp.terminal.hardware.GerenciadorHardware;
import com.suxberger.erp.terminal.impressao.Layouts;
import com.suxberger.erp.terminal.licenca.LicencaViewModel;
import com.suxberger.erp.terminal.licenca.ServicoDeLicencaHttp;
import com.suxberger.erp.terminal.licenca.TelaLicencaVencida;
import com.suxberger.erp.terminal.navegacao.JanelaPrincipal;
import com.suxberger.erp.terminal.navegacao.Modulo;
import com.suxberger.erp.terminal.navegacao.Navegador;
import com.suxberger.erp.terminal.navegacao.Tela;
import com.suxberger.erp.terminal.notificacoes.CentralDeNotificacoes;
import com.suxberger.erp.terminal.pareamento.AlteracaoDeServidorViewModel;
import com.suxberger.erp.terminal.pareamento.DialogoDeAlteracaoDeServidor;
import com.suxberger.erp.terminal.pareamento.PareamentoViewModel;
import com.suxberger.erp.terminal.pareamento.ServicoDePareamentoHttp;
import com.suxberger.erp.terminal.pareamento.TelaPareamento;
import com.suxberger.erp.terminal.sessao.ServicoDeSessaoHttp;
import com.suxberger.erp.terminal.sessao.SessaoOperador;
import com.suxberger.erp.terminal.sessao.VigiaDeInatividade;
import com.suxberger.erp.terminal.telas.aprovacoes.AprovacoesViewModel;
import com.suxberger.erp.terminal.telas.aprovacoes.ServicoDeAprovacoesHttp;
import com.suxberger.erp.terminal.telas.aprovacoes.TelaAprovacoes;
import com.suxberger.erp.terminal.telas.balanca.BalancaViewModel;
import com.suxberger.erp.terminal.telas.balanca.ServicoDeComandasHttp;
import com.suxberger.erp.terminal.telas.balanca.TelaBalanca;
import com.suxberger.erp.terminal.telas.cadastros.CadastrosViewModel;
import com.suxberger.erp.terminal.telas.cadastros.ServicoDeCadastrosHttp;
import com.suxberger.erp.terminal.telas.cadastros.TelaCadastros;
import com.suxberger.erp.terminal.telas.caixa.CaixaViewModel;
import com.suxberger.erp.terminal.telas.caixa.SaidaDoCaixa;
import com.suxberger.erp.terminal.telas.caixa.ServicoDeCaixaHttp;
import com.suxberger.erp.terminal.telas.caixa.TelaCaixa;
import com.suxberger.erp.terminal.telas.comum.Dialogos;
import com.suxberger.erp.terminal.telas.comum.TelaReconexao;
import com.suxberger.erp.terminal.telas.estoque.EstoqueViewModel;
import com.suxberger.erp.terminal.telas.estoque.ServicoDeEstoqueHttp;
import com.suxberger.erp.terminal.telas.estoque.TelaEstoque;
import com.suxberger.erp.terminal.telas.operadores.OperadoresViewModel;
import com.suxberger.erp.terminal.telas.operadores.ServicoDeOperadoresHttp;
import com.suxberger.erp.terminal.telas.operadores.TelaOperadores;
import com.suxberger.erp.terminal.telas.producao.FichasViewModel;
import com.suxberger.erp.terminal.telas.producao.ProducaoDoDiaViewModel;
import com.suxberger.erp.terminal.telas.producao.ServicoDeProducaoHttp;
import com.suxberger.erp.terminal.telas.producao.TelaProducao;
import com.suxberger.erp.terminal.telas.relatorios.RelatoriosViewModel;
import com.suxberger.erp.terminal.telas.relatorios.ServicoDeRelatoriosHttp;
import com.suxberger.erp.terminal.telas.relatorios.TelaRelatorios;
import com.suxberger.erp.terminal.telas.terminais.ServicoDeTerminaisHttp;
import com.suxberger.erp.terminal.telas.terminais.TelaTerminais;
import com.suxberger.erp.terminal.telas.terminais.TerminaisViewModel;
import com.suxberger.erp.terminal.ui.Sinalizador;
import com.suxberger.erp.terminal.ui.Tarefas;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.layout.StackPane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

/** Composição das dependências do terminal (injeção manual, sem Spring) e ciclo de vida da conexão. */
class Composicao {

    private static final Logger log = LoggerFactory.getLogger(Composicao.class);

    private final JanelaPrincipal janela;
    private final Path arquivo;
    private final JsonMapper json = JsonMapper.builder().build();
    private final Tarefas tarefas = new Tarefas(Executors.newVirtualThreadPerTaskExecutor(), Platform::runLater);
    private final ScheduledExecutorService agendador = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "reconexao");
        thread.setDaemon(true);
        return thread;
    });
    private final SessaoOperador sessao = new SessaoOperador();
    private final VigiaDeInatividade vigia = new VigiaDeInatividade(sessao, Clock.systemUTC());
    private final GerenciadorHardware hardware = new GerenciadorHardware(
            new FabricaPadrao(ArquivoDeConfiguracao.pastaDeDados().resolve("impressoes")));
    private final DescobertaHardware descoberta = new DescobertaHardwareReal();

    private ClienteWs ws;
    private ClienteApi api;
    private Navegador navegador;
    private CentralDeNotificacoes notificacoes;
    private Repetidor repetidor;
    private String nomeDoTerminal = "";

    Composicao(JanelaPrincipal janela, Path arquivo) {
        this.janela = janela;
        this.arquivo = arquivo;
    }

    VigiaDeInatividade vigia() {
        return vigia;
    }

    GerenciadorHardware hardware() {
        return hardware;
    }

    void iniciar() {
        Optional<ConfiguracaoTerminal> configuracao;
        try {
            configuracao = ArquivoDeConfiguracao.ler(arquivo);
        } catch (IOException | RuntimeException e) {
            log.error("Configuração inválida em {}", arquivo, e);
            janela.mostrarMensagem("Configuração inválida em " + arquivo + ": " + e.getMessage());
            return;
        }
        if (configuracao.isEmpty() || configuracao.get().identidade().isEmpty()) {
            mostrarPareamento(configuracao.map(ConfiguracaoTerminal::servidor));
            return;
        }
        conectar(configuracao.get());
    }

    void encerrar() {
        hardware.close();
        agendador.shutdownNow();
        if (ws != null) {
            ws.desconectar();
        }
    }

    private void mostrarPareamento(Optional<URI> servidorAnterior) {
        janela.mostrarOperador(null, () -> {}, () -> {}, () -> {});
        janela.mostrarNomeTerminal("");
        PareamentoViewModel modelo = new PareamentoViewModel(
                new ServicoDePareamentoHttp(json),
                tarefas,
                arquivo,
                servidorAnterior,
                VersaoApp.atual(),
                this::conectar);
        StackPane centro = new StackPane(new TelaPareamento(modelo));
        janela.mostrar(centro);
    }

    private void conectar(ConfiguracaoTerminal configuracao) {
        ConfiguracaoTerminal.Identidade identidade = configuracao.identidade().orElseThrow();
        MonitorConexao monitor = new MonitorConexao(
                (tarefa, atraso) -> agendador.schedule(tarefa, atraso.toMillis(), TimeUnit.MILLISECONDS),
                Platform::runLater);
        java.util.function.Supplier<Map<String, String>> cabecalhos = () -> {
            Map<String, String> mapa = new HashMap<>();
            mapa.put(Cabecalhos.TERMINAL_ID, identidade.terminalId().toString());
            mapa.put(Cabecalhos.TERMINAL_CHAVE, identidade.chave());
            mapa.put(Cabecalhos.VERSAO_APP, VersaoApp.atual());
            sessao.token().ifPresent(t -> mapa.put(Cabecalhos.AUTORIZACAO, Cabecalhos.PREFIXO_BEARER + t));
            return mapa;
        };
        ClienteApi api = new ClienteApi(configuracao.servidor(), json, cabecalhos, monitor);
        this.api = api;
        CentralDeNotificacoes notificacoes = new CentralDeNotificacoes(Platform::runLater, json);
        this.notificacoes = notificacoes;
        this.repetidor = new Repetidor(monitor);
        ws = new ClienteWs(configuracao.enderecoWebSocket(), json, cabecalhos, new ClienteWs.Ouvinte() {
            @Override
            public void mensagem(MensagemWs mensagem) {
                notificacoes.publicar(mensagem);
            }

            @Override
            public void desconectado(Throwable causa) {
                monitor.perdeuConexao(causa);
            }
        });

        Navegador navegador = new Navegador(
                janela,
                sessao,
                new ServicoDeSessaoHttp(api),
                tarefas,
                this::criarTela,
                () -> voltarAoPareamento(configuracao));
        this.navegador = navegador;
        // Roda na thread de reconexão: aplica o hardware (pode abrir portas) e informa o que foi detectado.
        Atualizacao atualizacao = atualizacao(configuracao);
        monitor.definirConector(new ConectorServidor(
                api,
                ws,
                recebida -> {
                    hardware.aplicar(recebida);
                    informarHardwareDetectado(api);
                    Platform.runLater(() -> aplicar(recebida, navegador));
                },
                VersaoApp.atual(),
                atualizacao::necessaria,
                atualizacao::disponivel));

        TelaReconexao reconexao = new TelaReconexao(
                monitor,
                () -> DialogoDeAlteracaoDeServidor.abrir(new AlteracaoDeServidorViewModel(
                        configuracao,
                        new ServicoDePareamentoHttp(json),
                        tarefas,
                        navegador.erros(),
                        ArquivoDeConfiguracao::gravar,
                        () -> Reinicio.reiniciar(List.of("--config=" + arquivo)))));
        monitor.estadoProperty().addListener((obs, antes, agora) -> {
            if (agora == EstadoConexao.CONECTADO) {
                janela.removerCamada(JanelaPrincipal.CAMADA_RECONEXAO);
            } else {
                janela.mostrarCamada(JanelaPrincipal.CAMADA_RECONEXAO, reconexao);
            }
        });
        janela.conectadoProperty().bind(monitor.estadoProperty().isEqualTo(EstadoConexao.CONECTADO));
        janela.mostrarCamada(JanelaPrincipal.CAMADA_RECONEXAO, reconexao);

        // Caixa que não bateu: quem pode aprovar é avisado em qualquer terminal.
        notificacoes.assinar(TipoMensagem.CAIXA_AGUARDANDO_APROVACAO, mensagem -> {
            if (sessao.tem(com.suxberger.erp.contrato.acesso.Permissao.APROVAR_FECHAMENTO_CAIXA)) {
                var dados = notificacoes.dados(mensagem, com.suxberger.erp.contrato.ws.CaixaAguardandoAprovacao.class);
                janela.mostrarAviso("Um caixa não bateu (diferença "
                        + com.suxberger.erp.terminal.ui.Formatos.dinheiro(dados.diferencaTotal())
                        + ") e aguarda a sua aprovação: menu \"Aprovações de caixa\" ou no terminal do caixa.");
            }
        });
        // Licença: consulta ao conectar, quando o servidor avisa e a cada 30 minutos (o dia vira).
        LicencaViewModel licenca = new LicencaViewModel(
                new ServicoDeLicencaHttp(api),
                tarefas,
                navegador.erros(),
                () -> Dialogos.pedirPin("Instalar licença (PIN do suporte ou da gerência)"));
        TelaLicencaVencida bloqueio = new TelaLicencaVencida(licenca);
        licenca.situacaoProperty().addListener((obs, antes, agora) -> {
            if (agora != null && agora.bloqueada()) {
                janela.mostrarCamada(JanelaPrincipal.CAMADA_LICENCA, bloqueio);
            } else {
                janela.removerCamada(JanelaPrincipal.CAMADA_LICENCA);
            }
            if (agora != null && agora.avisar()) {
                janela.mostrarAviso(agora.mensagem());
            }
        });
        monitor.estadoProperty().addListener((obs, antes, agora) -> {
            if (agora == EstadoConexao.CONECTADO) {
                licenca.consultar();
            }
        });
        notificacoes.assinar(TipoMensagem.LICENCA_ALTERADA, mensagem -> licenca.consultar());
        agendador.scheduleAtFixedRate(licenca::consultar, 30, 30, TimeUnit.MINUTES);

        // Teste de hardware pedido pelo técnico de outra máquina: executa aqui e devolve, sem depender de operador.
        ExecutorDeTestes executorDeTestes = new ExecutorDeTestes(hardware, () -> nomeDoTerminal, Duration.ofSeconds(5));
        notificacoes.assinar(TipoMensagem.TESTE_HARDWARE_SOLICITADO, mensagem -> {
            TesteHardwareSolicitado pedido = notificacoes.dados(mensagem, TesteHardwareSolicitado.class);
            tarefas.executar(
                    () -> {
                        ResultadoTesteHardware resultado = executorDeTestes.executar(pedido.tipo());
                        api.put("/api/v1/terminais/eu/testes/" + pedido.testeId(), resultado, Void.class);
                        return resultado;
                    },
                    resultado -> log.info("Teste de hardware {}: {}", pedido.tipo(), resultado.descricao()),
                    erro -> log.warn("Não foi possível devolver o teste de hardware: {}", erro.getMessage()));
        });
        notificacoes.assinar(TipoMensagem.SESSAO_ENCERRADA, mensagem -> {
            SessaoEncerrada dados = notificacoes.dados(mensagem, SessaoEncerrada.class);
            if (sessao.atual()
                    .filter(s -> s.operador().id().equals(dados.operadorId()))
                    .isPresent()) {
                navegador.sessaoEncerrada();
            }
        });
        notificacoes.assinar(
                TipoMensagem.CONFIG_TERMINAL_ALTERADA,
                mensagem -> tarefas.executar(
                        () -> {
                            ConfiguracaoDoTerminal recebida =
                                    api.get("/api/v1/terminais/eu", ConfiguracaoDoTerminal.class);
                            hardware.aplicar(recebida);
                            return recebida;
                        },
                        recebida -> aplicar(recebida, navegador),
                        erro -> navegador.erros().tratar(erro)));

        monitor.aoConectar(navegador::recarregar);
        monitor.aoRecusar(() -> voltarAoPareamento(configuracao));
        navegador.mostrarLogin();
        monitor.iniciar();
    }

    /** Configuração do terminal vinda do servidor: nome, tela inicial, bloqueio por inatividade e hardware. */
    private void aplicar(ConfiguracaoDoTerminal configuracao, Navegador navegador) {
        janela.mostrarNomeTerminal(configuracao.nome());
        nomeDoTerminal = configuracao.nome();
        navegador.definirTelaInicial(configuracao.telaInicial());
        vigia.definirLimite(
                Duration.ofSeconds(configuracao.configuracao().tela().bloqueioInatividadeSegundos()));
    }

    /**
     * Atualização automática: baixa o instalador publicado no servidor e o executa (o aplicativo fecha). A camada
     * "atualizando" cobre tudo enquanto isso.
     */
    private Atualizacao atualizacao(ConfiguracaoTerminal configuracao) {
        Atualizacao atualizacao = new Atualizacao(
                VersaoApp.atual(),
                nome -> {
                    Path destino =
                            Files.createTempDirectory("erp-buffet-atualizacao").resolve(nome);
                    HttpResponse<Path> resposta = HttpClient.newHttpClient()
                            .send(
                                    HttpRequest.newBuilder(configuracao
                                                    .servidor()
                                                    .resolve("/api/v1/versao/instalador-do-terminal"))
                                            .build(),
                                    HttpResponse.BodyHandlers.ofFile(destino));
                    if (resposta.statusCode() != 200) {
                        throw new IOException("o servidor respondeu " + resposta.statusCode());
                    }
                    return destino;
                },
                instalador -> {
                    new ProcessBuilder(instalador.toString()).start();
                    Platform.runLater(() -> {
                        Platform.exit();
                        System.exit(0);
                    });
                },
                System.getProperty("os.name", "").toLowerCase().startsWith("windows"),
                Platform::runLater);
        javafx.scene.control.Label texto = new javafx.scene.control.Label();
        texto.textProperty().bind(atualizacao.mensagemProperty());
        texto.setWrapText(true);
        texto.getStyleClass().add("titulo");
        javafx.scene.layout.VBox camada =
                new javafx.scene.layout.VBox(24, new javafx.scene.control.ProgressIndicator(), texto);
        camada.setAlignment(javafx.geometry.Pos.CENTER);
        camada.getStyleClass().add("bloqueio");
        atualizacao.mensagemProperty().addListener((obs, antes, agora) -> {
            if (agora == null || agora.isBlank()) {
                janela.removerCamada(JanelaPrincipal.CAMADA_ATUALIZACAO);
            } else {
                janela.mostrarCamada(JanelaPrincipal.CAMADA_ATUALIZACAO, camada);
            }
        });
        return atualizacao;
    }

    private void informarHardwareDetectado(ClienteApi api) {
        try {
            HardwareEncontrado encontrado = descoberta.descobrir();
            api.put(
                    "/api/v1/terminais/eu/hardware-detectado",
                    new HardwareDetectado(encontrado.portasSeriais(), encontrado.impressorasDoSistema()),
                    Void.class);
        } catch (RuntimeException e) {
            log.warn("Não foi possível informar o hardware detectado: {}", e.getMessage());
        }
    }

    private Tela criarTela(Modulo modulo) {
        return switch (modulo) {
            case TERMINAIS ->
                new TelaTerminais(new TerminaisViewModel(new ServicoDeTerminaisHttp(api), tarefas, navegador.erros()));
            case PESAGEM -> telaDeBalanca();
            case CAIXA -> telaDeCaixa();
            case CADASTROS -> {
                CadastrosViewModel modelo =
                        new CadastrosViewModel(new ServicoDeCadastrosHttp(api), tarefas, navegador.erros());
                TelaCadastros tela = new TelaCadastros(modelo);
                yield tela;
            }
            case APROVACOES -> telaDeAprovacoes();
            case PRODUCAO -> {
                ServicoDeProducaoHttp servico = new ServicoDeProducaoHttp(api);
                yield new TelaProducao(
                        new FichasViewModel(
                                servico,
                                tarefas,
                                navegador.erros(),
                                sessao.tem(com.suxberger.erp.contrato.acesso.Permissao.GERENCIAR_ESTOQUE)),
                        new ProducaoDoDiaViewModel(
                                servico,
                                tarefas,
                                repetidor,
                                navegador.erros(),
                                UUID::randomUUID,
                                sessao::tem,
                                Dialogos::pedirPin,
                                Clock.systemDefaultZone()));
            }
            case ESTOQUE ->
                new TelaEstoque(new EstoqueViewModel(
                        new ServicoDeEstoqueHttp(api), tarefas, repetidor, navegador.erros(), UUID::randomUUID));
            case RELATORIOS ->
                new TelaRelatorios(new RelatoriosViewModel(
                        new ServicoDeRelatoriosHttp(api),
                        tarefas,
                        navegador.erros(),
                        (nome, pdf) -> hardware.impressoraA4()
                                .orElseThrow(() ->
                                        new IllegalStateException("nenhuma impressora A4 configurada neste terminal"))
                                .imprimirPdf(nome, pdf),
                        () -> nomeDoTerminal,
                        Clock.systemDefaultZone()));
            case OPERADORES ->
                new TelaOperadores(new OperadoresViewModel(
                        new ServicoDeOperadoresHttp(api), tarefas, navegador.erros(), sessao::tem));
        };
    }

    private Tela telaDeBalanca() {
        BalancaViewModel modelo = new BalancaViewModel(
                new ServicoDeComandasHttp(api),
                tarefas,
                repetidor,
                navegador.erros(),
                Sinalizador.doSistema(),
                UUID::randomUUID,
                this::imprimirTicket);
        Runnable configurar = () -> modelo.configurar(hardware.configuracaoDaBalanca(), hardware.estadoDaBalanca());
        TelaBalanca tela = new TelaBalanca(modelo, () -> {
            configurar.run();
            modelo.carregarProdutos();
        });
        tela.cancelarAoSair(hardware.ouvirBalanca(leitura -> Platform.runLater(() -> modelo.receberLeitura(leitura))));
        tela.cancelarAoSair(hardware.aoMudar(() -> Platform.runLater(configurar)));
        tela.cancelarAoSair(notificacoes.assinar(
                TipoMensagem.COMANDA_ALTERADA,
                m -> modelo.comandaAlterada(
                        notificacoes.dados(m, ComandaAlterada.class).comandaId())));
        tela.cancelarAoSair(notificacoes.assinar(TipoMensagem.CATALOGO_ALTERADO, m -> modelo.carregarProdutos()));
        configurar.run();
        modelo.carregarProdutos();
        return tela;
    }

    private Tela telaDeCaixa() {
        CaixaViewModel modelo = new CaixaViewModel(
                new ServicoDeCaixaHttp(api),
                tarefas,
                repetidor,
                navegador.erros(),
                Sinalizador.doSistema(),
                UUID::randomUUID,
                sessao,
                saidaDoCaixa(),
                Dialogos::pedirPin);
        TelaCaixa tela = new TelaCaixa(modelo);
        tela.cancelarAoSair(notificacoes.assinar(
                TipoMensagem.COMANDA_ALTERADA,
                m -> modelo.comandaMudou(
                        notificacoes.dados(m, ComandaAlterada.class).comandaId())));
        tela.cancelarAoSair(notificacoes.assinar(
                TipoMensagem.COMANDA_FECHADA,
                m -> modelo.comandaMudou(notificacoes
                        .dados(m, com.suxberger.erp.contrato.ws.ComandaFechada.class)
                        .comandaId())));
        tela.cancelarAoSair(notificacoes.assinar(TipoMensagem.CATALOGO_ALTERADO, m -> modelo.carregarProdutos()));
        tela.cancelarAoSair(notificacoes.assinar(TipoMensagem.CAIXA_FECHAMENTO_DECIDIDO, m -> {
            CaixaFechamentoDecidido dados = notificacoes.dados(m, CaixaFechamentoDecidido.class);
            modelo.fechamentoDecidido(dados.sessaoId(), dados.decisao());
        }));
        return tela;
    }

    private Tela telaDeAprovacoes() {
        AprovacoesViewModel modelo =
                new AprovacoesViewModel(new ServicoDeAprovacoesHttp(api), tarefas, navegador.erros());
        TelaAprovacoes tela = new TelaAprovacoes(modelo);
        tela.cancelarAoSair(notificacoes.assinar(TipoMensagem.CAIXA_AGUARDANDO_APROVACAO, m -> modelo.carregar()));
        tela.cancelarAoSair(notificacoes.assinar(TipoMensagem.CAIXA_FECHAMENTO_DECIDIDO, m -> modelo.carregar()));
        return tela;
    }

    /** Impressões e gaveta do caixa nos dispositivos do terminal (simulados até a fase de hardware real). */
    private SaidaDoCaixa saidaDoCaixa() {
        return new SaidaDoCaixa() {
            @Override
            public boolean comprovante(Comanda comanda, String operador) {
                return imprimir(Layouts.comprovanteDeFechamento(comanda, operador, nomeDoTerminal));
            }

            @Override
            public boolean conferencia(Comanda comanda) {
                return imprimir(Layouts.conferenciaDeComanda(comanda, nomeDoTerminal));
            }

            @Override
            public boolean abrirGaveta() {
                return hardware.impressora(GerenciadorHardware.Finalidade.GAVETA)
                        .map(impressora -> {
                            impressora.abrirGaveta();
                            return true;
                        })
                        .orElse(false);
            }

            @Override
            public boolean relatorioDeCaixa(ConferenciaCaixa conferencia, String operador) {
                return imprimir(Layouts.relatorioDeCaixa(conferencia, operador, nomeDoTerminal));
            }

            private boolean imprimir(DocumentoImpressao documento) {
                return hardware.impressora(GerenciadorHardware.Finalidade.COMPROVANTE)
                        .map(impressora -> {
                            impressora.imprimir(documento);
                            return true;
                        })
                        .orElse(false);
            }
        };
    }

    private void imprimirTicket(BalancaViewModel.PesagemLancada lancada, BalancaViewModel modelo) {
        hardware.impressora(GerenciadorHardware.Finalidade.TICKET_PESAGEM)
                .ifPresent(impressora -> tarefas.executar(
                        () -> impressora.imprimir(
                                Layouts.ticketDePesagem(lancada.comanda(), lancada.item(), nomeDoTerminal)),
                        () -> {},
                        erro -> modelo.avisar("Pesagem lançada, mas o ticket não foi impresso: " + erro.getMessage())));
    }

    /** O servidor não reconhece mais este terminal: apaga as credenciais locais e volta ao pareamento. */
    private void voltarAoPareamento(ConfiguracaoTerminal configuracao) {
        log.warn("Terminal recusado pelo servidor; voltando ao pareamento");
        if (ws != null) {
            ws.desconectar();
        }
        sessao.encerrar();
        janela.conectadoProperty().unbind();
        janela.conectadoProperty().set(false);
        janela.removerCamada(JanelaPrincipal.CAMADA_RECONEXAO);
        janela.removerCamada(JanelaPrincipal.CAMADA_LOGIN);
        try {
            ArquivoDeConfiguracao.gravar(
                    new ConfiguracaoTerminal(configuracao.arquivo(), configuracao.servidor(), Optional.empty()));
        } catch (IOException e) {
            log.error("Não foi possível apagar as credenciais em {}", configuracao.arquivo(), e);
        }
        mostrarPareamento(Optional.of(configuracao.servidor()));
    }
}
