package com.suxberger.erp.terminal.atualizacao;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.api.VersaoDoSistema;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AtualizacaoTest {

    private static final VersaoDoSistema COM_INSTALADOR =
            new VersaoDoSistema("1.1.0", "ErpBuffet-Terminal-1.1.0.exe", "1.1.0");

    private final List<String> baixados = new ArrayList<>();
    private final List<Path> executados = new ArrayList<>();
    private RuntimeException falhaNoDownload;

    private Atualizacao atualizacao(boolean windows) {
        return new Atualizacao(
                "1.0.0",
                nome -> {
                    if (falhaNoDownload != null) {
                        throw falhaNoDownload;
                    }
                    baixados.add(nome);
                    return Path.of("/tmp", nome);
                },
                executados::add,
                windows,
                Runnable::run);
    }

    @Test
    void baixaEExecutaOInstaladorUmaVezSo() {
        Atualizacao atualizacao = atualizacao(true);

        atualizacao.necessaria(COM_INSTALADOR);
        atualizacao.necessaria(COM_INSTALADOR);

        assertThat(baixados).containsExactly("ErpBuffet-Terminal-1.1.0.exe");
        assertThat(executados).containsExactly(Path.of("/tmp", "ErpBuffet-Terminal-1.1.0.exe"));
        assertThat(atualizacao.mensagemProperty().get()).contains("Instalando a versão 1.1.0");
    }

    @Test
    void semInstaladorNoServidorPedeOTecnico() {
        Atualizacao atualizacao = atualizacao(true);

        atualizacao.necessaria(new VersaoDoSistema("1.1.0", null, null));

        assertThat(baixados).isEmpty();
        assertThat(atualizacao.mensagemProperty().get())
                .isEqualTo(
                        "Este terminal (versão 1.0.0) precisa ser atualizado para a versão 1.1.0 do servidor. Chame o técnico.");
    }

    @Test
    void foraDoWindowsSoAvisa() {
        Atualizacao atualizacao = atualizacao(false);

        atualizacao.necessaria(COM_INSTALADOR);

        assertThat(baixados).isEmpty();
        assertThat(atualizacao.mensagemProperty().get()).contains("Chame o técnico");
    }

    @Test
    void falhaNoDownloadPermiteTentarDeNovo() {
        Atualizacao atualizacao = atualizacao(true);
        falhaNoDownload = new IllegalStateException("rede caiu");

        atualizacao.necessaria(COM_INSTALADOR);
        assertThat(atualizacao.mensagemProperty().get()).contains("falhou (rede caiu)");

        falhaNoDownload = null;
        atualizacao.necessaria(COM_INSTALADOR);
        assertThat(executados).hasSize(1);
    }

    @Test
    void atualizacaoDisponivelBaixaEExecuta() {
        Atualizacao atualizacao = atualizacao(true);

        atualizacao.disponivel(COM_INSTALADOR);

        assertThat(executados).containsExactly(Path.of("/tmp", "ErpBuffet-Terminal-1.1.0.exe"));
    }

    @Test
    void atualizacaoDisponivelQueFalhaNaoBloqueiaOTerminal() {
        Atualizacao atualizacao = atualizacao(true);
        falhaNoDownload = new RuntimeException("rede");

        atualizacao.disponivel(COM_INSTALADOR);

        assertThat(atualizacao.mensagemProperty().get()).isEmpty();
    }

    @Test
    void atualizacaoDisponivelForaDoWindowsNaoFazNada() {
        Atualizacao atualizacao = atualizacao(false);

        atualizacao.disponivel(COM_INSTALADOR);

        assertThat(baixados).isEmpty();
        assertThat(atualizacao.mensagemProperty().get()).isEmpty();
    }
}
