package com.suxberger.erp.terminal.pareamento;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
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
    private final List<ConfiguracaoTerminal> pareados = new ArrayList<>();
    private RuntimeException falha;
    private URI servidorUsado;

    private PareamentoViewModel modelo() {
        ServicoDePareamento servico = (servidor, codigo, versao) -> {
            servidorUsado = servidor;
            if (falha != null) {
                throw falha;
            }
            return new CredenciaisTerminal(terminalId, "chave-" + codigo, "Caixa 1");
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
    void pareamentoGravaAsCredenciaisEContinua() throws Exception {
        PareamentoViewModel modelo = modelo();
        modelo.servidorProperty().set("http://192.168.0.10:8080/");
        modelo.codigoProperty().set("ABCD2345");

        modelo.parear();

        assertThat(servidorUsado).isEqualTo(URI.create("http://192.168.0.10:8080"));
        assertThat(pareados).hasSize(1);
        ConfiguracaoTerminal gravada =
                ArquivoDeConfiguracao.ler(pasta.resolve("terminal.properties")).orElseThrow();
        assertThat(gravada.identidade()).contains(new ConfiguracaoTerminal.Identidade(terminalId, "chave-ABCD2345"));
    }

    @Test
    void enderecoInvalidoNaoTentaParear() {
        PareamentoViewModel modelo = modelo();
        modelo.servidorProperty().set("192.168.0.10");
        modelo.codigoProperty().set("ABCD2345");

        modelo.parear();

        assertThat(servidorUsado).isNull();
        assertThat(modelo.mensagemProperty().get()).contains("endereço do servidor");
    }

    @Test
    void codigoRecusadoMostraAMensagemDoServidor() {
        falha = Fixtures.erro("CODIGO_PAREAMENTO_INVALIDO", 422);
        PareamentoViewModel modelo = modelo();
        modelo.servidorProperty().set("http://servidor:8080");
        modelo.codigoProperty().set("XXXX");

        modelo.parear();

        assertThat(pareados).isEmpty();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("detalhe CODIGO_PAREAMENTO_INVALIDO");
        assertThat(modelo.ocupadoProperty().get()).isFalse();
    }

    @Test
    void servidorForaDoArExplicaOProblema() {
        falha = new ServidorIndisponivelException("x", null);
        PareamentoViewModel modelo = modelo();
        modelo.servidorProperty().set("http://servidor:8080");
        modelo.codigoProperty().set("ABCD2345");

        modelo.parear();

        assertThat(modelo.mensagemProperty().get()).contains("Servidor não encontrado");
    }
}
