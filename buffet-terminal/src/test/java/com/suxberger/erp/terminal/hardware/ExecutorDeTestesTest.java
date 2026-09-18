package com.suxberger.erp.terminal.hardware;

import static com.suxberger.erp.terminal.hardware.GerenciadorHardwareTest.configuracao;
import static com.suxberger.erp.terminal.hardware.GerenciadorHardwareTest.termica;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.ResultadoTesteHardware;
import com.suxberger.erp.contrato.hardware.TipoTesteHardware;
import com.suxberger.erp.hardware.ErroDeHardware;
import com.suxberger.erp.hardware.balanca.LeituraPeso;
import com.suxberger.erp.terminal.impressao.PdfSimples;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class ExecutorDeTestesTest {

    private static final Impressora CAIXA = termica("Térmica Caixa");

    private final GerenciadorHardwareTest.FabricaContadora fabrica = new GerenciadorHardwareTest.FabricaContadora();
    private final GerenciadorHardware hardware = new GerenciadorHardware(fabrica);
    private final ExecutorDeTestes executor = new ExecutorDeTestes(hardware, () -> "Caixa 1", Duration.ofMillis(300));

    @Test
    void imprimePaginaDeTesteNaTermica() {
        hardware.aplicar(configuracao(ConfiguracaoBalanca.nenhuma(), CAIXA, CAIXA));

        ResultadoTesteHardware resultado = executor.executar(TipoTesteHardware.IMPRIMIR_TESTE);

        assertThat(resultado.ok()).isTrue();
        assertThat(resultado.descricao()).contains("comprovante: impressa");
        assertThat(fabrica.saidas).containsExactly("Térmica Caixa: Página de teste");
    }

    @Test
    void falhaDaImpressoraVoltaComoFalha() {
        hardware.aplicar(configuracao(ConfiguracaoBalanca.nenhuma(), CAIXA, null));
        fabrica.falhaNaImpressao = new ErroDeHardware("sem papel");

        ResultadoTesteHardware resultado = executor.executar(TipoTesteHardware.IMPRIMIR_TESTE);

        assertThat(resultado.ok()).isFalse();
        assertThat(resultado.descricao()).contains("sem papel");
    }

    @Test
    void semHardwareConfiguradoDizOQueFalta() {
        hardware.aplicar(configuracao(ConfiguracaoBalanca.nenhuma(), null, null));

        assertThat(executor.executar(TipoTesteHardware.IMPRIMIR_TESTE).descricao())
                .isEqualTo("Nenhuma impressora configurada neste terminal.");
        assertThat(executor.executar(TipoTesteHardware.ABRIR_GAVETA).ok()).isFalse();
        assertThat(executor.executar(TipoTesteHardware.LER_BALANCA).descricao())
                .isEqualTo("Nenhuma balança configurada neste terminal.");
    }

    @Test
    void abreAGaveta() {
        hardware.aplicar(configuracao(ConfiguracaoBalanca.nenhuma(), CAIXA, CAIXA));

        assertThat(executor.executar(TipoTesteHardware.ABRIR_GAVETA).ok()).isTrue();
        assertThat(fabrica.saidas).containsExactly("Térmica Caixa: gaveta");
    }

    @Test
    void leABalanca() throws Exception {
        hardware.aplicar(configuracao(ConfiguracaoBalanca.simulada(), null, null));

        CompletableFuture<ResultadoTesteHardware> resultado =
                CompletableFuture.supplyAsync(() -> executor.executar(TipoTesteHardware.LER_BALANCA));
        Thread.sleep(50);
        fabrica.ouvinteDaBalanca.accept(new LeituraPeso.Estavel(520));

        assertThat(resultado.get().ok()).isTrue();
        assertThat(resultado.get().descricao()).contains("0,520 kg");
    }

    @Test
    void balancaQueNaoMandaLeituraFalhaNoPrazo() {
        hardware.aplicar(configuracao(ConfiguracaoBalanca.simulada(), null, null));

        ResultadoTesteHardware resultado = executor.executar(TipoTesteHardware.LER_BALANCA);

        assertThat(resultado.ok()).isFalse();
        assertThat(resultado.descricao()).startsWith("Nenhuma leitura da balança");
    }

    @Test
    void pdfDeTesteEhUmPdfDeUmaPagina() {
        String pdf = new String(PdfSimples.umaPagina(List.of("Teste (A4)")), StandardCharsets.ISO_8859_1);

        assertThat(pdf)
                .startsWith("%PDF-1.4")
                .contains("/Count 1")
                .contains("(Teste \\(A4\\)) '")
                .endsWith("%%EOF\n");
    }
}
