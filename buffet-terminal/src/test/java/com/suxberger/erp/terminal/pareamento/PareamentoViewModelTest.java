package com.suxberger.erp.terminal.pareamento;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.ParearTerminal;
import com.suxberger.erp.contrato.acesso.TerminalCadastrado;
import com.suxberger.erp.terminal.Fixtures;
import com.suxberger.erp.terminal.api.ServidorIndisponivelException;
import com.suxberger.erp.terminal.config.ArquivoDeConfiguracao;
import com.suxberger.erp.terminal.config.ConfiguracaoTerminal;
import com.suxberger.erp.terminal.ui.Tarefas;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PareamentoViewModelTest {

    @TempDir
    Path pasta;

    private final UUID terminalId = UUID.randomUUID();
    private final TerminalCadastrado caixaAntigo = new TerminalCadastrado(UUID.randomUUID(), "Caixa 1", true, null);
    private final List<ConfiguracaoTerminal> pareados = new ArrayList<>();
    private final List<ParearTerminal> pedidos = new ArrayList<>();
    private RuntimeException falha;
    private URI servidorUsado;

    private PareamentoViewModel modelo() {
        ServicoDePareamento servico = new ServicoDePareamento() {
            @Override
            public List<TerminalCadastrado> terminais(URI servidor, String senha) {
                if (falha != null) {
                    throw falha;
                }
                return List.of(caixaAntigo);
            }

            @Override
            public CredenciaisTerminal parear(URI servidor, ParearTerminal pedido) {
                servidorUsado = servidor;
                pedidos.add(pedido);
                if (falha != null) {
                    throw falha;
                }
                return new CredenciaisTerminal(terminalId, "chave-nova", "Caixa 1");
            }
        };
        return new PareamentoViewModel(
                servico,
                Tarefas.sincronas(),
                pasta.resolve("terminal.properties"),
                Optional.empty(),
                "1.0",
                pareados::add);
    }

    @Test
    void tecnicoPareiaComASenhaEONomeEAsCredenciaisSaoGravadas() throws Exception {
        PareamentoViewModel modelo = preenchido();

        modelo.parear();

        assertThat(servidorUsado).isEqualTo(URI.create("http://192.168.0.10:8080"));
        assertThat(pedidos).singleElement().satisfies(p -> {
            assertThat(p.senhaInstalacao()).isEqualTo("segredo");
            assertThat(p.nomeTerminal()).isEqualTo("Caixa 1");
            assertThat(p.substituirTerminalId()).isNull();
        });
        assertThat(pareados).hasSize(1);
        assertThat(ArquivoDeConfiguracao.ler(pasta.resolve("terminal.properties"))
                        .orElseThrow()
                        .identidade())
                .contains(new ConfiguracaoTerminal.Identidade(terminalId, "chave-nova"));
        assertThat(modelo.senhaProperty().get()).as("a senha não fica na tela").isEmpty();
    }

    @Test
    void substituirMaquinaEnviaOTerminalEscolhido() {
        PareamentoViewModel modelo = preenchido();
        modelo.substituirProperty().set(true);
        modelo.buscarTerminais();
        assertThat(modelo.terminais()).containsExactly(caixaAntigo);

        modelo.terminalSubstituidoProperty().set(caixaAntigo);
        modelo.parear();

        assertThat(pedidos).singleElement().satisfies(p -> {
            assertThat(p.substituirTerminalId()).isEqualTo(caixaAntigo.id());
            assertThat(p.nomeTerminal()).isNull();
        });
    }

    @Test
    void senhaENomeSaoObrigatorios() {
        PareamentoViewModel modelo = preenchido();
        modelo.senhaProperty().set("");
        modelo.parear();
        assertThat(modelo.mensagemProperty().get()).contains("senha de instalação");

        modelo.senhaProperty().set("segredo");
        modelo.nomeProperty().set(" ");
        modelo.parear();
        assertThat(modelo.mensagemProperty().get()).contains("nome do terminal");
        assertThat(pedidos).isEmpty();
    }

    @Test
    void senhaErradaMostraAMensagemDoServidor() {
        falha = Fixtures.erro("SENHA_INSTALACAO_INVALIDA", 401);
        PareamentoViewModel modelo = preenchido();

        modelo.parear();

        assertThat(pareados).isEmpty();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("detalhe SENHA_INSTALACAO_INVALIDA");
        assertThat(modelo.ocupadoProperty().get()).isFalse();
    }

    @Test
    void servidorForaDoArExplicaOProblema() {
        falha = new ServidorIndisponivelException("x", null);
        PareamentoViewModel modelo = preenchido();

        modelo.parear();

        assertThat(modelo.mensagemProperty().get()).contains("Servidor não encontrado");
    }

    @Test
    void servidorPeloNomeRecebeHttpEPortaPadrao() {
        assertThat(PareamentoViewModel.endereco("BUFFET-SERVIDOR")).contains(URI.create("http://BUFFET-SERVIDOR:8080"));
        assertThat(PareamentoViewModel.endereco(" buffet-servidor.local/ "))
                .contains(URI.create("http://buffet-servidor.local:8080"));
        assertThat(PareamentoViewModel.endereco("192.168.0.10")).contains(URI.create("http://192.168.0.10:8080"));
        assertThat(PareamentoViewModel.endereco("http://servidor:9090/api"))
                .contains(URI.create("http://servidor:9090"));
    }

    @Test
    void servidorEmBrancoNaoTentaParear() {
        PareamentoViewModel modelo = preenchido();
        modelo.servidorProperty().set("http://");

        modelo.parear();

        assertThat(pedidos).isEmpty();
        assertThat(modelo.mensagemProperty().get()).contains("nome do servidor");
    }

    private PareamentoViewModel preenchido() {
        PareamentoViewModel modelo = modelo();
        modelo.servidorProperty().set("http://192.168.0.10:8080/");
        modelo.senhaProperty().set("segredo");
        modelo.nomeProperty().set("Caixa 1");
        return modelo;
    }
}
