package com.suxberger.erp.instalador.ui;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.Executor;
import com.suxberger.erp.instalador.ExecutorSimulado;
import com.suxberger.erp.instalador.Pastas;
import com.suxberger.erp.licenca.ArquivoDeLicenca;
import com.suxberger.erp.licenca.Chaves;
import com.suxberger.erp.licenca.Licenca;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AssistenteViewModelTest {

    @TempDir
    Path base;

    private ExecutorSimulado executor;

    private static final KeyPair EMPRESA = Chaves.gerarPar();
    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-09-19T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    private Path licenca(LocalDate validaAte, java.security.PrivateKey chave) throws Exception {
        return Files.writeString(
                base.resolve("licenca-" + validaAte + ".lic"),
                ArquivoDeLicenca.emitir(
                        new Licenca(UUID.randomUUID(), "Buffet da Ana", 4, validaAte, 5, LocalDate.of(2026, 9, 19)),
                        chave));
    }

    private AssistenteViewModel modelo(Pastas pastas, ExecutorSimulado executor) {
        this.executor = executor;
        return new AssistenteViewModel(
                pastas,
                respostas -> new Contexto(
                        respostas, pastas, base.resolve("pacote"), executor, (l, p) -> true, linha -> {}, true),
                "1.0.0",
                Runnable::run,
                Runnable::run,
                EMPRESA.getPublic(),
                RELOGIO);
    }

    private void preencher(AssistenteViewModel modelo) throws Exception {
        modelo.restaurante.set("Buffet da Ana");
        modelo.porta.set("18090");
        modelo.senha.set("senha-segura");
        modelo.confirmacaoDaSenha.set("senha-segura");
        modelo.pin.set("4321");
        modelo.confirmacaoDoPin.set("4321");
        modelo.arquivoDeLicenca.set(
                licenca(LocalDate.of(2027, 9, 30), EMPRESA.getPrivate()).toString());
        modelo.primeiroBackup.set("9:15");
        modelo.segundoBackup.set("");
    }

    @Test
    void perguntasConferidasAntesDeConfirmar() throws Exception {
        AssistenteViewModel modelo = modelo(Pastas.simuladas(base), new ExecutorSimulado());
        modelo.comecar();
        assertThat(modelo.etapaProperty().get()).isEqualTo(AssistenteViewModel.Etapa.PERGUNTAS);

        preencher(modelo);
        modelo.confirmacaoDaSenha.set("outra");
        modelo.porta.set("x");
        modelo.conferir();
        assertThat(modelo.etapaProperty().get()).isEqualTo(AssistenteViewModel.Etapa.PERGUNTAS);
        assertThat(modelo.mensagemProperty().get())
                .contains("A porta precisa ser um número.")
                .contains("A confirmação da senha de instalação não confere.");

        modelo.porta.set("18090");
        modelo.confirmacaoDaSenha.set("senha-segura");
        modelo.conferir();
        assertThat(modelo.etapaProperty().get()).isEqualTo(AssistenteViewModel.Etapa.CONFIRMACAO);
        assertThat(modelo.respostas().horariosDeBackup()).containsExactly(LocalTime.of(9, 15));
        assertThat(modelo.licenca().terminais()).isEqualTo(4);
        assertThat(modelo.respostas().licenca()).isEqualTo(Files.readString(Path.of(modelo.arquivoDeLicenca.get())));
    }

    @Test
    void instalaEMostraOResumo() throws Exception {
        AssistenteViewModel modelo = modelo(
                Pastas.simuladas(base),
                new ExecutorSimulado(c -> c.getFirst().equals("hostname")
                        ? new Executor.Resultado(0, "buffet-servidor")
                        : new Executor.Resultado(0, "")));
        modelo.comecar();
        preencher(modelo);
        modelo.conferir();

        modelo.instalar();

        assertThat(modelo.etapaProperty().get())
                .as(modelo.mensagemProperty().get())
                .isEqualTo(AssistenteViewModel.Etapa.CONCLUIDO);
        assertThat(modelo.passos()).allMatch(p -> p.situacao() == AssistenteViewModel.Situacao.OK);
        assertThat(modelo.resumoProperty().get().nomeDaMaquina()).isEqualTo("BUFFET-SERVIDOR");
        assertThat(modelo.resumoProperty().get().porta()).isEqualTo(18090);
    }

    @Test
    void falhaMarcaOPassoEMostraOMotivo() throws Exception {
        AssistenteViewModel modelo = modelo(
                Pastas.simuladas(base),
                new ExecutorSimulado(c -> c.getFirst().endsWith("pg_ctl.exe")
                        ? new Executor.Resultado(1, "serviço já existe")
                        : new Executor.Resultado(0, "")));
        modelo.comecar();
        preencher(modelo);
        modelo.conferir();

        modelo.instalar();

        assertThat(modelo.etapaProperty().get()).isEqualTo(AssistenteViewModel.Etapa.FALHOU);
        assertThat(modelo.mensagemProperty().get()).contains("serviço do banco").contains("serviço já existe");
        assertThat(modelo.passos())
                .extracting(AssistenteViewModel.LinhaDoPasso::situacao)
                .contains(AssistenteViewModel.Situacao.FALHOU);
    }

    @Test
    void licencaDeOutraChaveOuVencidaNaoPassa() throws Exception {
        AssistenteViewModel modelo = modelo(Pastas.simuladas(base), new ExecutorSimulado());
        modelo.comecar();
        preencher(modelo);

        modelo.arquivoDeLicenca.set(
                licenca(LocalDate.of(2027, 1, 1), Chaves.gerarPar().getPrivate())
                        .toString());
        modelo.conferir();
        assertThat(modelo.mensagemProperty().get()).contains("assinatura");

        modelo.arquivoDeLicenca.set(
                licenca(LocalDate.of(2026, 9, 1), EMPRESA.getPrivate()).toString());
        modelo.conferir();
        assertThat(modelo.mensagemProperty().get()).contains("já está vencida");
        assertThat(modelo.etapaProperty().get()).isEqualTo(AssistenteViewModel.Etapa.PERGUNTAS);
    }

    @Test
    void maquinaJaInstaladaVaiDiretoParaAAtualizacao() throws Exception {
        Pastas pastas = Pastas.simuladas(base);
        Files.createDirectories(pastas.configuracao());
        Files.writeString(pastas.arquivoDeConfiguracao(), """
                buffet.restaurante.nome=Buffet da Ana
                server.port=9090
                spring.datasource.url=jdbc:postgresql://localhost:5434/buffet
                """);
        AssistenteViewModel modelo = modelo(pastas, new ExecutorSimulado());

        assertThat(modelo.atualizacao()).isTrue();
        modelo.comecar();
        assertThat(modelo.etapaProperty().get()).isEqualTo(AssistenteViewModel.Etapa.CONFIRMACAO);
        assertThat(modelo.respostas().porta()).isEqualTo(9090);

        modelo.instalar();
        assertThat(modelo.etapaProperty().get()).isEqualTo(AssistenteViewModel.Etapa.CONCLUIDO);
        assertThat(executor.linhas()).noneMatch(l -> l.contains("initdb"));
    }
}
