package com.suxberger.erp.terminal.hardware;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.ConfiguracaoDoTerminal;
import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.ConfiguracaoGaveta;
import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.ConfiguracaoImpressao;
import com.suxberger.erp.contrato.hardware.ConfiguracaoTela;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.ModoImpressao;
import com.suxberger.erp.contrato.hardware.TipoBalanca;
import com.suxberger.erp.contrato.hardware.TipoImpressora;
import com.suxberger.erp.hardware.ErroDeHardware;
import com.suxberger.erp.hardware.balanca.Balanca;
import com.suxberger.erp.hardware.balanca.LeituraPeso;
import com.suxberger.erp.hardware.impressao.DocumentoImpressao;
import com.suxberger.erp.hardware.impressao.ImpressoraA4;
import com.suxberger.erp.terminal.hardware.GerenciadorHardware.Finalidade;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class GerenciadorHardwareTest {

    /** Fábrica que registra o que criou e o que foi parado. */
    static class FabricaContadora implements FabricaDeDispositivos {
        final List<String> criados = new ArrayList<>();
        final List<String> parados = new ArrayList<>();
        final List<String> saidas = new ArrayList<>();
        RuntimeException falhaNaImpressao;
        Consumer<LeituraPeso> ouvinteDaBalanca;

        @Override
        public Balanca balanca(ConfiguracaoBalanca configuracao) {
            if (configuracao.tipo() == TipoBalanca.TOLEDO_PRT1) {
                throw new ErroDeHardware("porta " + configuracao.porta() + " inexistente");
            }
            criados.add("balanca");
            return new Balanca() {
                @Override
                public void iniciar(Consumer<LeituraPeso> ouvinte) {
                    ouvinteDaBalanca = ouvinte;
                }

                @Override
                public void parar() {
                    parados.add("balanca");
                }
            };
        }

        @Override
        public com.suxberger.erp.hardware.impressao.Impressora termica(Impressora cadastrada, ModoImpressao modo) {
            criados.add("termica " + cadastrada.nome());
            return new com.suxberger.erp.hardware.impressao.Impressora() {
                @Override
                public void imprimir(DocumentoImpressao documento) {
                    if (falhaNaImpressao != null) {
                        throw falhaNaImpressao;
                    }
                    saidas.add(cadastrada.nome() + ": " + documento.titulo());
                }

                @Override
                public void abrirGaveta() {
                    saidas.add(cadastrada.nome() + ": gaveta");
                }
            };
        }

        @Override
        public ImpressoraA4 a4(Impressora cadastrada, ModoImpressao modo) {
            criados.add("a4 " + cadastrada.nome());
            return (nome, pdf) -> {};
        }
    }

    private static final Impressora CAIXA = termica("Térmica Caixa");
    private static final Impressora BALCAO = termica("Térmica Balcão");

    private final FabricaContadora fabrica = new FabricaContadora();
    private final GerenciadorHardware gerenciador = new GerenciadorHardware(fabrica);

    @Test
    void terminalSemHardwareNaoCriaNada() {
        gerenciador.aplicar(configuracao(ConfiguracaoBalanca.nenhuma(), null, null));

        assertThat(fabrica.criados).isEmpty();
        assertThat(gerenciador.estadoDaBalanca().situacao()).isEqualTo(EstadoDispositivo.Situacao.NAO_CONFIGURADO);
        assertThat(gerenciador.impressora(Finalidade.COMPROVANTE)).isEmpty();
    }

    @Test
    void aplicaBalancaEImpressorasPorFinalidade() {
        gerenciador.aplicar(configuracao(ConfiguracaoBalanca.simulada(), CAIXA, CAIXA));

        assertThat(fabrica.criados).containsExactly("balanca", "termica Térmica Caixa", "termica Térmica Caixa");
        assertThat(gerenciador.estadoDaBalanca().pronto()).isTrue();
        assertThat(gerenciador.impressora(Finalidade.COMPROVANTE)).isPresent();
        assertThat(gerenciador.impressora(Finalidade.GAVETA)).isPresent();
        assertThat(gerenciador.impressora(Finalidade.TICKET_PESAGEM)).isEmpty();
    }

    @Test
    void reaplicarAMesmaConfiguracaoNaoRecriaNada() {
        ConfiguracaoDoTerminal configuracao = configuracao(ConfiguracaoBalanca.simulada(), CAIXA, null);
        gerenciador.aplicar(configuracao);
        fabrica.criados.clear();

        gerenciador.aplicar(configuracao);

        assertThat(fabrica.criados).isEmpty();
        assertThat(fabrica.parados).isEmpty();
    }

    @Test
    void trocarSoAImpressoraNaoMexeNaBalanca() {
        gerenciador.aplicar(configuracao(ConfiguracaoBalanca.simulada(), CAIXA, null));
        fabrica.criados.clear();

        gerenciador.aplicar(configuracao(ConfiguracaoBalanca.simulada(), BALCAO, null));

        assertThat(fabrica.criados).containsExactly("termica Térmica Balcão");
        assertThat(fabrica.parados).isEmpty();
    }

    @Test
    void falhaNaBalancaViraEstadoDeErroSemImpedirAsImpressoras() {
        ConfiguracaoBalanca toledo =
                new ConfiguracaoBalanca(TipoBalanca.TOLEDO_PRT1, "COM9", 9600, 20, 3, true, List.of(), null, 200, 0);

        gerenciador.aplicar(configuracao(toledo, CAIXA, null));

        assertThat(gerenciador.estadoDaBalanca().situacao()).isEqualTo(EstadoDispositivo.Situacao.ERRO);
        assertThat(gerenciador.estadoDaBalanca().descricao()).contains("COM9");
        assertThat(gerenciador.impressora(Finalidade.COMPROVANTE)).isPresent();
    }

    @Test
    void ouvintesDaBalancaContinuamDepoisDeTrocarABalanca() {
        List<LeituraPeso> recebidas = new ArrayList<>();
        gerenciador.ouvirBalanca(recebidas::add);
        gerenciador.aplicar(configuracao(ConfiguracaoBalanca.simulada(), null, null));
        ConfiguracaoBalanca outra =
                new ConfiguracaoBalanca(TipoBalanca.SIMULADA, null, 9600, 50, 3, true, List.of(300), null, 200, 0);

        gerenciador.aplicar(configuracao(outra, null, null));
        fabrica.ouvinteDaBalanca.accept(new LeituraPeso.Estavel(300));

        assertThat(fabrica.parados).containsExactly("balanca");
        assertThat(recebidas).containsExactly(new LeituraPeso.Estavel(300));
    }

    static ConfiguracaoDoTerminal configuracao(ConfiguracaoBalanca balanca, Impressora comprovante, Impressora gaveta) {
        List<Impressora> impressoras = new ArrayList<>();
        if (comprovante != null) {
            impressoras.add(comprovante);
        }
        if (gaveta != null && !impressoras.contains(gaveta)) {
            impressoras.add(gaveta);
        }
        return new ConfiguracaoDoTerminal(
                UUID.randomUUID(),
                "Caixa",
                TelaInicial.CAIXA,
                new ConfiguracaoHardware(
                        balanca,
                        new ConfiguracaoImpressao(comprovante == null ? null : comprovante.id(), null, null),
                        new ConfiguracaoGaveta(gaveta == null ? null : gaveta.id()),
                        ConfiguracaoTela.padrao()),
                impressoras,
                ModoImpressao.SIMULADA);
    }

    static Impressora termica(String nome) {
        return new Impressora(
                UUID.randomUUID(),
                nome,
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
    }
}
