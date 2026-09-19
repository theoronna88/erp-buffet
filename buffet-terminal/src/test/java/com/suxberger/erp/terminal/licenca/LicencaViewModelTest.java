package com.suxberger.erp.terminal.licenca;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.licenca.SituacaoLicenca;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LicencaViewModelTest {

    private static final SituacaoLicenca VENCIDA = new SituacaoLicenca(
            SituacaoLicenca.Estado.VENCIDA, "Buffet", 3, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 6), "venceu");
    private static final SituacaoLicenca VALIDA = new SituacaoLicenca(
            SituacaoLicenca.Estado.VALIDA, "Buffet", 3, LocalDate.of(2027, 9, 1), LocalDate.of(2027, 9, 6), "");

    @TempDir
    Path pasta;

    private final List<String> instaladas = new ArrayList<>();
    private Optional<String> pin = Optional.of("4444");

    private final LicencaViewModel modelo = new LicencaViewModel(
            new ServicoDeLicenca() {
                @Override
                public SituacaoLicenca situacao() {
                    return VENCIDA;
                }

                @Override
                public SituacaoLicenca instalar(String conteudo, Optional<String> autorizador) {
                    instaladas.add(conteudo.strip() + " " + autorizador.orElse("-"));
                    return VALIDA;
                }
            },
            Tarefas.sincronas(),
            TratamentoDeErros.soMensagens(),
            () -> pin);

    @Test
    void consultaMostraOBloqueio() {
        modelo.consultar();

        assertThat(modelo.situacaoProperty().get().bloqueada()).isTrue();
    }

    @Test
    void instalaOArquivoComOPinEDesbloqueia() throws Exception {
        Path arquivo = Files.writeString(pasta.resolve("buffet.lic"), "dados.assinatura\n");
        modelo.consultar();

        modelo.instalar(arquivo);

        assertThat(instaladas).containsExactly("dados.assinatura 4444");
        assertThat(modelo.situacaoProperty().get().bloqueada()).isFalse();
        assertThat(modelo.mensagemProperty().get()).startsWith("Licença instalada");
    }

    @Test
    void semPinNaoInstala() throws Exception {
        pin = Optional.empty();

        modelo.instalar(Files.writeString(pasta.resolve("buffet.lic"), "x"));

        assertThat(instaladas).isEmpty();
    }
}
