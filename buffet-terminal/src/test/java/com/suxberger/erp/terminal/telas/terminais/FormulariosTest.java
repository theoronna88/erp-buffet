package com.suxberger.erp.terminal.telas.terminais;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.ConfiguracaoGaveta;
import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.ConfiguracaoImpressao;
import com.suxberger.erp.contrato.hardware.ConfiguracaoTela;
import com.suxberger.erp.contrato.hardware.HardwareDetectado;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.contrato.hardware.TipoBalanca;
import com.suxberger.erp.contrato.hardware.TipoImpressora;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FormulariosTest {

    static final Impressora TERMICA = new Impressora(
            UUID.randomUUID(),
            "Térmica Caixa",
            TipoImpressora.TERMICA_REDE,
            true,
            "192.168.0.50",
            9100,
            null,
            null,
            null,
            48,
            true,
            true);

    static Terminal terminal(ConfiguracaoHardware configuracao) {
        return new Terminal(
                UUID.randomUUID(),
                "Caixa 1",
                true,
                null,
                "dev",
                TelaInicial.CAIXA,
                configuracao,
                new HardwareDetectado(List.of("COM3"), List.of()));
    }

    @Test
    void carregarESalvarSemMudarNadaDevolveAMesmaConfiguracao() {
        ConfiguracaoHardware original = new ConfiguracaoHardware(
                ConfiguracaoBalanca.simulada(),
                new ConfiguracaoImpressao(TERMICA.id(), null, null),
                new ConfiguracaoGaveta(TERMICA.id()),
                new ConfiguracaoTela(true, 120));
        Terminal terminal = terminal(original);
        FormularioDeTerminal formulario = new FormularioDeTerminal();

        formulario.carregar(terminal, List.of(TERMICA));
        AlterarTerminal alteracao = formulario.paraAlteracao();

        assertThat(alteracao.nome()).isEqualTo("Caixa 1");
        assertThat(alteracao.telaInicial()).isEqualTo(TelaInicial.CAIXA);
        assertThat(alteracao.configuracao()).isEqualTo(original);
    }

    @Test
    void trocarParaToledoLevaAPortaEscolhida() {
        FormularioDeTerminal formulario = new FormularioDeTerminal();
        formulario.carregar(terminal(ConfiguracaoHardware.padrao()), List.of());

        formulario.tipoBalanca.set(TipoBalanca.TOLEDO_PRT1);
        formulario.portaBalanca.set(" COM3 ");
        formulario.comprovante.set(TERMICA);

        AlterarTerminal alteracao = formulario.paraAlteracao();
        assertThat(alteracao.configuracao().balanca().porta()).isEqualTo("COM3");
        assertThat(alteracao.configuracao().impressao().comprovante()).isEqualTo(TERMICA.id());
    }

    @Test
    void pesosSimuladosAceitamVirgulaEspacoOuPontoEVirgula() {
        assertThat(FormularioDeTerminal.pesos("180, 245;320  410")).containsExactly(180, 245, 320, 410);
        assertThat(FormularioDeTerminal.pesos(" ")).isEmpty();
    }

    @Test
    void numeroInvalidoExplicaOCampo() {
        FormularioDeTerminal formulario = new FormularioDeTerminal();
        formulario.carregar(terminal(ConfiguracaoHardware.padrao()), List.of());
        formulario.pesoMinimo.set("vinte");

        assertThatThrownBy(formulario::paraAlteracao).hasMessageContaining("peso mínimo");
    }

    @Test
    void impressoraUsbLevaTerminalEPortaENaoLevaIp() {
        FormularioDeImpressora formulario = new FormularioDeImpressora();
        Terminal balanca = terminal(ConfiguracaoHardware.padrao());
        formulario.nome.set("Térmica Balança");
        formulario.tipo.set(TipoImpressora.TERMICA_SERIAL);
        formulario.ip.set("10.0.0.1");
        formulario.terminal.set(balanca);
        formulario.portaSerial.set("COM4");

        SalvarImpressora dados = formulario.paraSalvar();

        assertThat(dados.ip()).isNull();
        assertThat(dados.porta()).isNull();
        assertThat(dados.terminalId()).isEqualTo(balanca.id());
        assertThat(dados.portaSerial()).isEqualTo("COM4");
        assertThat(dados.baud()).isEqualTo(9600);
    }

    @Test
    void editarImpressoraGuardaOIdParaAlterar() {
        FormularioDeImpressora formulario = new FormularioDeImpressora();

        formulario.carregar(TERMICA, List.of());

        assertThat(formulario.id()).contains(TERMICA.id());
        assertThat(formulario.paraSalvar().ip()).isEqualTo("192.168.0.50");
    }
}
