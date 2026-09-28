package com.suxberger.erp.instalador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.instalador.passos.AgendarBackup;
import com.suxberger.erp.instalador.passos.Concluir;
import com.suxberger.erp.instalador.passos.CopiarArquivos;
import com.suxberger.erp.instalador.passos.CriarBanco;
import com.suxberger.erp.instalador.passos.GravarConfiguracao;
import com.suxberger.erp.instalador.passos.IniciarServidor;
import com.suxberger.erp.instalador.passos.LiberarFirewall;
import com.suxberger.erp.instalador.passos.PublicarInstaladorDoTerminal;
import com.suxberger.erp.instalador.passos.RegistrarServico;
import com.suxberger.erp.instalador.passos.VerificarRequisitos;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A instalação inteira com executor falso: comandos na ordem certa e arquivos gerados. */
class InstalacaoTest {

    private static final Respostas RESPOSTAS = new Respostas(
            "Café & Cia: Asa Sul",
            18080,
            "senha-do-tecnico",
            "1234",
            "dados.assinatura",
            List.of(LocalTime.of(15, 30), LocalTime.of(23, 30)),
            30);

    @TempDir
    Path base;

    private final List<String> registro = new ArrayList<>();
    private final ExecutorSimulado executor =
            new ExecutorSimulado(comando -> comando.getFirst().equals("hostname")
                    ? new Executor.Resultado(0, "servidor-buffet\n")
                    : new Executor.Resultado(0, ""));

    private Contexto contexto(Executor executor) {
        return new Contexto(
                RESPOSTAS,
                Pastas.simuladas(base),
                base.resolve("pacote"),
                executor,
                (limite, pronto) -> pronto.getAsBoolean(),
                registro::add,
                true);
    }

    /** A porta 5432 ocupada: o banco vai para a 5433. */
    private List<Passo> passos() {
        List<Passo> passos = new ArrayList<>(Instalacao.nova("1.0.0"));
        passos.set(0, new VerificarRequisitos(porta -> porta != 5432));
        return passos;
    }

    @Test
    void instalacaoNovaNaOrdemCerta() {
        Contexto contexto = contexto(executor);

        Instalacao.Resumo resumo = Instalacao.executar(passos(), contexto, semAndamento(), false);

        assertThat(resumo).isEqualTo(new Instalacao.Resumo("SERVIDOR-BUFFET", 18080, "senha-do-tecnico", false));
        assertThat(contexto.portaDoBanco()).isEqualTo(5433);
        List<String> programas = executor.executados().stream()
                .map(c -> Path.of(c.getFirst()).getFileName().toString() + (c.size() > 1 ? " " + c.get(1) : ""))
                .toList();
        assertThat(programas)
                .containsExactly(
                        "net session",
                        "initdb.exe -D",
                        "icacls " + Pastas.simuladas(base).banco(),
                        "pg_ctl.exe register",
                        "sc start",
                        "pg_isready.exe -h",
                        "psql.exe -h",
                        "psql.exe -h",
                        "icacls " + Pastas.simuladas(base).arquivoDeConfiguracao(),
                        "icacls " + Pastas.simuladas(base).senhaDoBackup(),
                        "ErpBuffetServidor.exe install",
                        "ErpBuffetServidor.exe start",
                        "netsh advfirewall",
                        "netsh advfirewall",
                        "schtasks /Create",
                        "schtasks /Create",
                        "cmd /c",
                        "hostname");
    }

    @Test
    void bancoSoLocalComSenhasGeradasSemArquivoDeSenhaSobrando() throws Exception {
        Contexto contexto = contexto(executor);

        Instalacao.executar(passos(), contexto, semAndamento(), false);

        Pastas pastas = Pastas.simuladas(base);
        assertThat(Files.readString(pastas.banco().resolve("postgresql.conf")))
                .contains("listen_addresses = 'localhost'")
                .contains("port = 5433");
        assertThat(Files.readString(pastas.banco().resolve("pg_hba.conf")))
                .contains("127.0.0.1/32")
                .contains("::1/128")
                .doesNotContain("0.0.0.0");
        assertThat(pastas.dados().resolve("pg-inicial.tmp")).doesNotExist();
        assertThat(contexto.senhaDoPostgres()).hasSize(24).isNotEqualTo(contexto.senhaDoBuffet());
        assertThat(executor.linhas())
                .anyMatch(l -> l.endsWith("CREATE ROLE buffet LOGIN PASSWORD '" + contexto.senhaDoBuffet() + "'"))
                .anyMatch(l -> l.contains("--auth=scram-sha-256"));
    }

    @Test
    void configuracaoDoServidorComTudoQueOTecnicoInformou() throws Exception {
        Contexto contexto = contexto(executor);

        Instalacao.executar(passos(), contexto, semAndamento(), false);

        Pastas pastas = Pastas.simuladas(base);
        Properties configuracao = new Properties();
        configuracao.load(new StringReader(Files.readString(pastas.arquivoDeConfiguracao())));
        assertThat(configuracao)
                .containsEntry("server.port", "18080")
                .containsEntry("spring.datasource.url", "jdbc:postgresql://localhost:5433/buffet")
                .containsEntry("spring.datasource.username", "buffet")
                .containsEntry("spring.datasource.password", contexto.senhaDoBuffet())
                .containsEntry("buffet.instalacao.senha", "senha-do-tecnico")
                .containsEntry(
                        "buffet.licenca.arquivo", pastas.licenca().toString().replace('\\', '/'))
                .containsEntry("buffet.acesso.pin-inicial", "1234")
                .containsEntry("buffet.impressao.modo", "REAL")
                .containsEntry("buffet.restaurante.nome", "Café & Cia: Asa Sul");
        assertThat(Files.readString(pastas.licenca())).isEqualTo("dados.assinatura\n");
        assertThat(Files.readString(pastas.senhaDoBackup()))
                .isEqualTo("localhost:5433:buffet:buffet:" + contexto.senhaDoBuffet() + "\n");
        assertThat(Files.readString(pastas.configuracao().resolve("instalacao.txt")))
                .contains("SERVIDOR-BUFFET")
                .doesNotContain("senha-do-tecnico")
                .doesNotContain(contexto.senhaDoBuffet());
    }

    @Test
    void servicoDependeDoBancoEReiniciaSozinho() throws Exception {
        Instalacao.executar(passos(), contexto(executor), semAndamento(), false);

        Pastas pastas = Pastas.simuladas(base);
        assertThat(Files.readString(pastas.servidor().resolve("ErpBuffetServidor.xml")))
                .contains("<depend>ErpBuffetBanco</depend>")
                .contains("<startmode>Automatic</startmode>")
                .contains("<onfailure action=\"restart\"")
                .contains("-Dbuffet.config=\"" + pastas.arquivoDeConfiguracao() + "\"")
                .contains("%BASE%\\runtime\\bin\\java.exe");
        assertThat(executor.linhas())
                .anyMatch(l -> l.contains("localport=18080") && l.contains("action=allow"))
                .anyMatch(l -> l.contains("/ST 15:30") && l.contains("/RU SYSTEM"))
                .anyMatch(l -> l.contains("/ST 23:30"));
    }

    @Test
    void backupComRotacaoERestauracao() throws Exception {
        Instalacao.executar(passos(), contexto(executor), semAndamento(), false);

        Pastas pastas = Pastas.simuladas(base);
        String backup = Files.readString(pastas.scripts().resolve("backup.cmd"), Arquivos.WINDOWS);
        assertThat(backup)
                .contains("-p 5433 -U buffet -F c")
                .contains("/d -30")
                .contains("set PGPASSFILE=" + pastas.senhaDoBackup())
                .contains("%%i");
        assertThat(Files.readString(pastas.scripts().resolve("restaurar.cmd"), Arquivos.WINDOWS))
                .contains("pg_restore.exe\" -h localhost -p 5433")
                .contains("--clean --if-exists")
                .contains("stop")
                .contains("start");
    }

    @Test
    void falhaParaNoPassoEExplica() {
        ExecutorSimulado quebrado = new ExecutorSimulado(c -> c.getFirst().endsWith("initdb.exe")
                ? new Executor.Resultado(1, "initdb: error: directory exists\nlinha final do erro")
                : new Executor.Resultado(0, ""));
        List<Integer> terminados = new ArrayList<>();

        assertThatThrownBy(() -> Instalacao.executar(
                        passos(),
                        contexto(quebrado),
                        new Instalacao.Andamento() {
                            @Override
                            public void comecou(int indice, Passo passo) {}

                            @Override
                            public void terminou(int indice, Passo passo) {
                                terminados.add(indice);
                            }
                        },
                        false))
                .isInstanceOf(FalhaNaInstalacao.class)
                .hasMessage("Não foi possível criar o banco de dados: linha final do erro");
        assertThat(terminados).containsExactly(0, 1);
        assertThat(quebrado.linhas()).noneMatch(l -> l.contains("pg_ctl"));
        assertThat(registro).anyMatch(l -> l.startsWith("FALHOU"));
    }

    @Test
    void naoApagaBancoExistente() throws Exception {
        Pastas pastas = Pastas.simuladas(base);
        Files.createDirectories(pastas.banco());
        Files.writeString(pastas.banco().resolve("PG_VERSION"), "17");

        assertThatThrownBy(() -> new CriarBanco().executar(contexto(executor)))
                .isInstanceOf(FalhaNaInstalacao.class)
                .hasMessageContaining("Já existe um banco");
        assertThat(executor.executados()).isEmpty();
    }

    @Test
    void portaDoServidorOcupadaImpedeAInstalacao() {
        assertThatThrownBy(() -> new VerificarRequisitos(porta -> porta != 18080).executar(contexto(executor)))
                .hasMessageContaining("A porta 18080 já está em uso");
    }

    @Test
    void atualizacaoLeAInstalacaoAnteriorETrocaSoOServidor() {
        Instalacao.executar(passos(), contexto(executor), semAndamento(), false);
        Pastas pastas = Pastas.simuladas(base);

        Respostas anteriores = Instalacao.respostasDaInstalacaoAnterior(pastas);
        assertThat(Instalacao.jaInstalado(pastas)).isTrue();
        assertThat(anteriores.porta()).isEqualTo(18080);
        assertThat(anteriores.restaurante()).isEqualTo("Café & Cia: Asa Sul");
        assertThat(Instalacao.portaDoBancoInstalado(pastas)).isEqualTo(5433);

        ExecutorSimulado outro = new ExecutorSimulado();
        Contexto atualizacao =
                new Contexto(anteriores, pastas, base.resolve("pacote"), outro, (l, p) -> true, registro::add, true);
        Instalacao.Resumo resumo =
                Instalacao.executar(Instalacao.atualizacao("1.1.0"), atualizacao, semAndamento(), true);

        assertThat(resumo.atualizacao()).isTrue();
        assertThat(outro.linhas())
                .noneMatch(l -> l.contains("initdb") || l.contains("psql") || l.contains("schtasks"))
                .anyMatch(l -> l.endsWith("ErpBuffetServidor.exe stop"))
                .anyMatch(l -> l.endsWith("ErpBuffetServidor.exe start"));
    }

    @Test
    void publicaOInstaladorDoTerminalETrocaOAntigo() throws Exception {
        Pastas pastas = Pastas.simuladas(base);
        Files.createDirectories(base.resolve("pacote/terminal"));
        Files.writeString(base.resolve("pacote/terminal/ErpBuffet-Terminal-1.0.0.exe"), "v1");
        Instalacao.executar(passos(), contexto(executor), semAndamento(), false);
        assertThat(pastas.atualizacoes().resolve("ErpBuffet-Terminal-1.0.0.exe"))
                .hasContent("v1");
        assertThat(Files.readString(pastas.arquivoDeConfiguracao())).containsOnlyOnce("buffet.atualizacoes.pasta=");

        Files.delete(base.resolve("pacote/terminal/ErpBuffet-Terminal-1.0.0.exe"));
        Files.writeString(base.resolve("pacote/terminal/ErpBuffet-Terminal-1.0.1.exe"), "v2");
        new PublicarInstaladorDoTerminal().executar(contexto(executor));

        assertThat(pastas.atualizacoes().resolve("ErpBuffet-Terminal-1.0.0.exe"))
                .doesNotExist();
        assertThat(pastas.atualizacoes().resolve("ErpBuffet-Terminal-1.0.1.exe"))
                .hasContent("v2");
        assertThat(Files.readString(pastas.arquivoDeConfiguracao())).containsOnlyOnce("buffet.atualizacoes.pasta=");
    }

    @Test
    void instaladorAntigoPresoNaoInterrompeAAtualizacao() throws Exception {
        Pastas pastas = Pastas.simuladas(base);
        Files.createDirectories(base.resolve("pacote/terminal"));
        Files.writeString(base.resolve("pacote/terminal/ErpBuffet-Terminal-1.0.1.exe"), "v2");
        Files.createDirectories(pastas.atualizacoes());
        Files.writeString(pastas.atualizacoes().resolve("ErpBuffet-Terminal-1.0.0.exe"), "v1");
        pastas.atualizacoes().toFile().setWritable(false);
        try {
            new PublicarInstaladorDoTerminal().executar(contexto(executor));
        } finally {
            pastas.atualizacoes().toFile().setWritable(true);
        }

        assertThat(registro)
                .anyMatch(linha -> linha.startsWith("AVISO: a atualização dos terminais não foi publicada"));
    }

    @Test
    void atualizacaoDeInstalacaoAntigaGanhaAPastaDeAtualizacoes() throws Exception {
        Pastas pastas = Pastas.simuladas(base);
        Files.createDirectories(pastas.configuracao());
        Files.writeString(pastas.arquivoDeConfiguracao(), "server.port=8080\n");

        new PublicarInstaladorDoTerminal().executar(contexto(executor));

        assertThat(Files.readString(pastas.arquivoDeConfiguracao())).contains("buffet.atualizacoes.pasta=");
    }

    @Test
    void passosTemNomesParaATela() {
        assertThat(Instalacao.nova("1").stream().map(Passo::nome))
                .containsExactly(
                        new VerificarRequisitos().nome(),
                        new CopiarArquivos(false).nome(),
                        new CriarBanco().nome(),
                        new GravarConfiguracao().nome(),
                        new PublicarInstaladorDoTerminal().nome(),
                        new RegistrarServico().nome(),
                        new IniciarServidor().nome(),
                        new LiberarFirewall().nome(),
                        new AgendarBackup().nome(),
                        new Concluir("1").nome());
    }

    private static Instalacao.Andamento semAndamento() {
        return new Instalacao.Andamento() {
            @Override
            public void comecou(int indice, Passo passo) {}

            @Override
            public void terminou(int indice, Passo passo) {}
        };
    }
}
