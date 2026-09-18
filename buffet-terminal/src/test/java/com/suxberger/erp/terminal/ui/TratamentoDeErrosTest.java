package com.suxberger.erp.terminal.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.terminal.Fixtures;
import com.suxberger.erp.terminal.api.ServidorIndisponivelException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TratamentoDeErrosTest {

    private final List<String> acoes = new ArrayList<>();
    private final TratamentoDeErros erros =
            new TratamentoDeErros(() -> acoes.add("pareamento"), () -> acoes.add("login"));

    @Test
    void terminalRevogadoVoltaAoPareamentoSemMensagem() {
        assertThat(erros.tratar(Fixtures.erro("TERMINAL_NAO_AUTORIZADO", 401))).isEmpty();
        assertThat(acoes).containsExactly("pareamento");
    }

    @Test
    void sessaoEncerradaVoltaAoLogin() {
        assertThat(erros.tratar(Fixtures.erro("SESSAO_NECESSARIA", 401))).isPresent();
        assertThat(acoes).containsExactly("login");
    }

    @Test
    void servidorForaDoArFicaComOMonitorDeConexao() {
        assertThat(erros.tratar(new ServidorIndisponivelException("x", null))).isEmpty();
        assertThat(acoes).isEmpty();
    }

    @Test
    void erroDeNegocioViraMensagem() {
        assertThat(erros.tratar(Fixtures.erro("SEM_PERMISSAO", 403)))
                .contains("Você não tem permissão para esta ação.");
    }
}
