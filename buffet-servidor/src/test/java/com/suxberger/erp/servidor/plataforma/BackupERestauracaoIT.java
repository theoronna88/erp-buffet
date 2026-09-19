package com.suxberger.erp.servidor.plataforma;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.CatalogoDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.testcontainers.containers.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Backup e restauração com os mesmos comandos do {@code backup.cmd} e do {@code restaurar.cmd} gravados pelo
 * instalador ({@code pg_dump -F c}; {@code pg_restore --clean --if-exists --no-owner -1}), numa cópia do banco dentro
 * do contêiner (o banco dos testes continua intacto).
 */
@TesteDeIntegracao
class BackupERestauracaoIT {

    private static final String TABELAS = """
            SELECT string_agg(t || '=' || n, ',' ORDER BY t) FROM (
              SELECT 'catalogo_produto' t, count(*) n FROM catalogo_produto UNION ALL
              SELECT 'vendas_comanda', count(*) FROM vendas_comanda UNION ALL
              SELECT 'acesso_operador', count(*) FROM acesso_operador UNION ALL
              SELECT 'plataforma_auditoria', count(*) FROM plataforma_auditoria UNION ALL
              SELECT 'flyway', count(*) FROM flyway_schema_history) c
            """;

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    @Autowired
    private PostgreSQLContainer banco;

    @Test
    void restaurarDevolveOBancoComoNoBackup() throws Exception {
        new CatalogoDeTeste(new ClienteHttp(porta), acessos.logado(acessos.novoOperador(GERENTE))).porQuilo("59.90");
        String usuario = banco.getUsername();
        String original = banco.getDatabaseName();

        executar("pg_dump", "-U", usuario, "-F", "c", "-f", "/tmp/buffet.dump", original);
        executar("createdb", "-U", usuario, "copia");
        executar("pg_restore", "-U", usuario, "-d", "copia", "--no-owner", "-1", "/tmp/buffet.dump");
        String noBackup = consultar(original, TABELAS);
        assertThat(consultar("copia", TABELAS)).isEqualTo(noBackup);

        // Estraga a cópia depois do backup (como um dia de uso ou um erro), e restaura por cima.
        consultar("copia", "UPDATE catalogo_produto SET preco = 0.01; SELECT 1");
        consultar("copia", "DROP TABLE vendas_item_comanda CASCADE; SELECT 1");
        executar(
                "pg_restore",
                "-U",
                usuario,
                "-d",
                "copia",
                "--clean",
                "--if-exists",
                "--no-owner",
                "-1",
                "/tmp/buffet.dump");

        assertThat(consultar("copia", TABELAS)).isEqualTo(noBackup);
        assertThat(consultar("copia", "SELECT count(*) FROM catalogo_produto WHERE preco = 0.01"))
                .isEqualTo("0");
        assertThat(consultar("copia", "SELECT count(*) FROM vendas_item_comanda"))
                .isEqualTo(consultar(original, "SELECT count(*) FROM vendas_item_comanda"));
        // O gatilho que impede alterar a auditoria voltou junto.
        assertThat(
                        consultar(
                                "copia",
                                "SELECT count(*) FROM pg_trigger WHERE tgrelid = 'plataforma_auditoria'::regclass AND NOT tgisinternal"))
                .isNotEqualTo("0");

        executar("dropdb", "-U", usuario, "copia");
    }

    private String consultar(String base, String sql) throws Exception {
        return executar("psql", "-U", banco.getUsername(), "-d", base, "-At", "-v", "ON_ERROR_STOP=1", "-c", sql)
                .strip()
                .lines()
                .reduce((a, b) -> b)
                .orElse("");
    }

    private String executar(String... comando) throws Exception {
        Container.ExecResult resultado = banco.execInContainer(comando);
        assertThat(resultado.getExitCode())
                .as(String.join(" ", comando) + "\n" + resultado.getStderr())
                .isZero();
        return resultado.getStdout();
    }
}
