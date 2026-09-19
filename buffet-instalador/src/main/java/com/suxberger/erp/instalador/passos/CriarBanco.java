package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Arquivos;
import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.FalhaNaInstalacao;
import com.suxberger.erp.instalador.Instalacao;
import com.suxberger.erp.instalador.Passo;
import com.suxberger.erp.instalador.Pastas;
import com.suxberger.erp.instalador.Senhas;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * PostgreSQL embutido: cria o banco com senhas geradas, aceitando conexão só desta máquina, registra o serviço do
 * Windows (início automático) e cria o usuário e o banco do sistema.
 */
public class CriarBanco implements Passo {

    @Override
    public String nome() {
        return "Criar o banco de dados";
    }

    @Override
    public void executar(Contexto contexto) throws Exception {
        Pastas pastas = contexto.pastas();
        if (Files.exists(pastas.banco().resolve("PG_VERSION"))) {
            throw new FalhaNaInstalacao("Já existe um banco em " + pastas.banco()
                    + ". Para não apagar dados, o instalador não continua: use a atualização ou remova a pasta.");
        }
        contexto.senhaDoPostgres(Senhas.gerar(24));
        contexto.senhaDoBuffet(Senhas.gerar(24));

        Arquivos.criarPasta(pastas.dados());
        Path arquivoDeSenha = pastas.dados().resolve("pg-inicial.tmp");
        Arquivos.gravar(arquivoDeSenha, contexto.senhaDoPostgres());
        try {
            contexto.exigir(
                    "Não foi possível criar o banco de dados",
                    List.of(
                            pastas.bin("initdb").toString(),
                            "-D",
                            pastas.banco().toString(),
                            "-U",
                            "postgres",
                            "--pwfile=" + arquivoDeSenha,
                            "-E",
                            "UTF8",
                            "--locale=C",
                            "--locale-provider=icu",
                            "--icu-locale=pt-BR",
                            "--auth=scram-sha-256"),
                    Map.of());
        } finally {
            Arquivos.apagar(arquivoDeSenha);
        }

        Files.createDirectories(pastas.banco());
        Files.writeString(
                pastas.banco().resolve("postgresql.conf"),
                "\n# ERP Buffet: só conexões desta máquina\nlisten_addresses = 'localhost'\nport = "
                        + contexto.portaDoBanco() + "\n",
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
        Arquivos.gravar(pastas.banco().resolve("pg_hba.conf"), """
                # ERP Buffet: só conexões desta máquina, com senha.
                host    all    all    127.0.0.1/32    scram-sha-256
                host    all    all    ::1/128         scram-sha-256
                """);

        // O serviço do banco roda como NETWORK SERVICE (S-1-5-20): precisa escrever na pasta do banco.
        contexto.exigir(
                "Não foi possível dar acesso à pasta do banco",
                "icacls",
                pastas.banco().toString(),
                "/grant",
                "*S-1-5-20:(OI)(CI)M");
        contexto.exigir(
                "Não foi possível registrar o serviço do banco",
                pastas.bin("pg_ctl").toString(),
                "register",
                "-N",
                Instalacao.SERVICO_BANCO,
                "-D",
                pastas.banco().toString(),
                "-S",
                "auto");
        contexto.exigir("Não foi possível iniciar o banco", "sc", "start", Instalacao.SERVICO_BANCO);
        boolean pronto = contexto.espera()
                .ate(
                        Duration.ofSeconds(60),
                        () -> contexto.executor()
                                .executar(
                                        pastas.bin("pg_isready").toString(),
                                        "-h",
                                        "localhost",
                                        "-p",
                                        String.valueOf(contexto.portaDoBanco()))
                                .ok());
        if (!pronto) {
            throw new FalhaNaInstalacao("O banco não respondeu em 60 segundos. Veja o log em "
                    + pastas.banco().resolve("log"));
        }

        Map<String, String> comoPostgres = Map.of("PGPASSWORD", contexto.senhaDoPostgres());
        for (String sql : List.of(
                "CREATE ROLE buffet LOGIN PASSWORD '" + contexto.senhaDoBuffet() + "'",
                "CREATE DATABASE buffet OWNER buffet ENCODING 'UTF8'")) {
            contexto.exigir(
                    "Não foi possível preparar o banco do sistema",
                    List.of(
                            pastas.bin("psql").toString(),
                            "-h",
                            "localhost",
                            "-p",
                            String.valueOf(contexto.portaDoBanco()),
                            "-U",
                            "postgres",
                            "-d",
                            "postgres",
                            "-v",
                            "ON_ERROR_STOP=1",
                            "-c",
                            sql),
                    comoPostgres);
        }
        contexto.registrar(
                "Banco pronto (serviço " + Instalacao.SERVICO_BANCO + ", porta " + contexto.portaDoBanco() + ").");
    }
}
