package com.suxberger.erp.servidor;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * PostgreSQL dos testes de integração: um único container por JVM, compartilhado por todos os contextos de teste
 * (cada teste limpa os dados de que depende).
 *
 * <p>{@code stop()} não faz nada de propósito: o Spring para os containers ao fechar cada contexto, e o primeiro a
 * fechar derrubaria o banco dos outros, que ficariam esperando o timeout do pool. Quem remove o container no fim da
 * JVM é o Ryuk do Testcontainers.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:17")) {
        @Override
        public void stop() {}
    };

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return POSTGRES;
    }
}
