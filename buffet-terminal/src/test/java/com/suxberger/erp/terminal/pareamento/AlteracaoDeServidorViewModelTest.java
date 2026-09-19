package com.suxberger.erp.terminal.pareamento;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.ParearTerminal;
import com.suxberger.erp.contrato.acesso.TerminalCadastrado;
import com.suxberger.erp.terminal.config.ConfiguracaoTerminal;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AlteracaoDeServidorViewModelTest {

    private static final UUID ESTE = UUID.randomUUID();
    private final ConfiguracaoTerminal atual = new ConfiguracaoTerminal(
            Path.of("terminal.properties"),
            URI.create("http://BUFFET-ANTIGO:8080"),
            Optional.of(new ConfiguracaoTerminal.Identidade(ESTE, "chave")));

    private final List<String> consultas = new ArrayList<>();
    private final List<ConfiguracaoTerminal> gravadas = new ArrayList<>();
    private int reinicios;
    private List<TerminalCadastrado> doServidor = List.of(new TerminalCadastrado(ESTE, "Caixa 1", true, null));

    private final ServicoDePareamento servico = new ServicoDePareamento() {
        @Override
        public List<TerminalCadastrado> terminais(URI servidor, String senhaInstalacao) {
            consultas.add(servidor + " " + senhaInstalacao);
            return doServidor;
        }

        @Override
        public CredenciaisTerminal parear(URI servidor, ParearTerminal pedido) {
            throw new UnsupportedOperationException();
        }
    };

    private final AlteracaoDeServidorViewModel modelo = new AlteracaoDeServidorViewModel(
            atual, servico, Tarefas.sincronas(), TratamentoDeErros.soMensagens(), gravadas::add, () -> reinicios++);

    @Test
    void comecaComOEnderecoAtual() {
        assertThat(modelo.endereco.get()).isEqualTo("BUFFET-ANTIGO:8080");
    }

    @Test
    void confereASenhaNoServidorNovoGravaEReinicia() {
        modelo.endereco.set("BUFFET-SERVIDOR");
        modelo.senha.set("senha-do-tecnico");

        modelo.alterar();

        assertThat(consultas).containsExactly("http://BUFFET-SERVIDOR:8080 senha-do-tecnico");
        assertThat(gravadas)
                .containsExactly(new ConfiguracaoTerminal(
                        atual.arquivo(), URI.create("http://BUFFET-SERVIDOR:8080"), atual.identidade()));
        assertThat(reinicios).isEqualTo(1);
    }

    @Test
    void servidorQueNaoConheceOTerminalNaoEhAceito() {
        doServidor = List.of(new TerminalCadastrado(UUID.randomUUID(), "Outro", true, null));
        modelo.endereco.set("OUTRO-SISTEMA");
        modelo.senha.set("senha");

        modelo.alterar();

        assertThat(gravadas).isEmpty();
        assertThat(reinicios).isZero();
        assertThat(modelo.mensagemProperty().get()).contains("não está cadastrado");
    }

    @Test
    void semSenhaOuEnderecoNaoConsulta() {
        modelo.endereco.set("BUFFET-SERVIDOR");
        modelo.alterar();
        modelo.endereco.set(" ");
        modelo.senha.set("x");
        modelo.alterar();

        assertThat(consultas).isEmpty();
        assertThat(modelo.mensagemProperty().get()).startsWith("Informe o nome do servidor");
    }
}
