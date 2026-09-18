package com.suxberger.erp.terminal.telas.terminais;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.contrato.hardware.StatusTesteHardware;
import com.suxberger.erp.contrato.hardware.TesteHardware;
import com.suxberger.erp.contrato.hardware.TipoTesteHardware;
import com.suxberger.erp.terminal.Fixtures;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TerminaisViewModelTest {

    private final Terminal caixa = FormulariosTest.terminal(ConfiguracaoHardware.padrao());
    private final List<String> chamadas = new ArrayList<>();
    private RuntimeException falha;

    private final ServicoDeTerminais servico = new ServicoDeTerminais() {
        @Override
        public List<Terminal> terminais() {
            chamadas.add("terminais");
            return List.of(caixa);
        }

        @Override
        public void revogar(UUID id) {
            chamadas.add("revogar");
        }

        @Override
        public Terminal alterar(UUID id, AlterarTerminal alteracao) {
            chamadas.add("alterar");
            if (falha != null) {
                throw falha;
            }
            return caixa;
        }

        @Override
        public List<Impressora> impressoras(Optional<UUID> utilizaveisPor) {
            return List.of(FormulariosTest.TERMICA);
        }

        @Override
        public Impressora salvarImpressora(Optional<UUID> id, SalvarImpressora dados) {
            chamadas.add("salvar impressora");
            return FormulariosTest.TERMICA;
        }

        @Override
        public void excluirImpressora(UUID id) {
            chamadas.add("excluir impressora");
        }

        @Override
        public TesteHardware solicitarTeste(UUID terminalId, TipoTesteHardware tipo) {
            chamadas.add("testar " + tipo);
            return teste(StatusTesteHardware.SOLICITADO, null);
        }

        @Override
        public TesteHardware consultarTeste(UUID terminalId, UUID testeId) {
            chamadas.add("consultar");
            return respostas.isEmpty() ? teste(StatusTesteHardware.SOLICITADO, null) : respostas.removeFirst();
        }
    };

    private final List<TesteHardware> respostas = new ArrayList<>();
    private final List<Duration> esperas = new ArrayList<>();

    private static TesteHardware teste(StatusTesteHardware status, String resultado) {
        return new TesteHardware(
                UUID.randomUUID(), UUID.randomUUID(), TipoTesteHardware.ABRIR_GAVETA, status, resultado, null, null);
    }

    private final TerminaisViewModel modelo =
            new TerminaisViewModel(servico, Tarefas.sincronas(), TratamentoDeErros.soMensagens(), esperas::add);

    @Test
    void testeRemotoAcompanhaAteOTerminalResponder() {
        respostas.add(teste(StatusTesteHardware.SOLICITADO, null));
        respostas.add(teste(StatusTesteHardware.OK, "Pulso de abertura enviado à gaveta."));

        modelo.testar(caixa, TipoTesteHardware.ABRIR_GAVETA);

        assertThat(chamadas).containsExactly("testar ABRIR_GAVETA", "consultar", "consultar");
        assertThat(esperas).hasSize(2);
        assertThat(modelo.mensagemProperty().get()).contains("ok: Pulso de abertura");
    }

    @Test
    void terminalQueNaoRespondeTemDesistencia() {
        modelo.testar(caixa, TipoTesteHardware.LER_BALANCA);

        assertThat(esperas).hasSize(TerminaisViewModel.CONSULTAS_DO_TESTE);
        assertThat(modelo.mensagemProperty().get()).contains("não respondeu");
    }

    @Test
    void carregaTerminaisEImpressoras() {
        modelo.carregar();

        assertThat(modelo.terminais()).containsExactly(caixa);
        assertThat(modelo.impressoras()).containsExactly(FormulariosTest.TERMICA);
    }

    @Test
    void formularioInvalidoNaoVaiAoServidor() {
        FormularioDeTerminal formulario = new FormularioDeTerminal();
        formulario.carregar(caixa, List.of());
        formulario.bloqueioSegundos.set("x");

        modelo.salvarTerminal(caixa, formulario, () -> chamadas.add("salvo"));

        assertThat(chamadas).isEmpty();
        assertThat(modelo.mensagemProperty().get()).contains("bloqueio");
    }

    @Test
    void configuracaoRecusadaMostraOMotivo() {
        falha = Fixtures.erro("CONFIGURACAO_INVALIDA", 422);
        FormularioDeTerminal formulario = new FormularioDeTerminal();
        formulario.carregar(caixa, List.of());

        modelo.salvarTerminal(caixa, formulario, () -> chamadas.add("salvo"));

        assertThat(chamadas).containsExactly("alterar");
        assertThat(modelo.mensagemProperty().get()).isEqualTo("detalhe CONFIGURACAO_INVALIDA");
    }

    @Test
    void revogarRecarregaALista() {
        modelo.revogar(caixa);

        assertThat(chamadas).containsExactly("revogar", "terminais");
        assertThat(modelo.mensagemProperty().get()).contains("revogado");
    }
}
