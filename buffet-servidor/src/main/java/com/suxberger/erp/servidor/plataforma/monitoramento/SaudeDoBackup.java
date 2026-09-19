package com.suxberger.erp.servidor.plataforma.monitoramento;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.stereotype.Component;

/**
 * Backup no {@code /actuator/health} (para o Zabbix): o arquivo mais novo da pasta de backup não pode ter mais de
 * {@code buffet.backup.horas-maximas}. Atrasado vira {@code WARNING}, que responde 200: os terminais continuam
 * vendo o servidor no ar.
 */
@Component("backup")
class SaudeDoBackup implements HealthIndicator {

    static final Status ALERTA = new Status("WARNING");

    private final String pasta;
    private final Duration maximo;
    private final Clock relogio;

    SaudeDoBackup(
            @Value("${buffet.backup.pasta:}") String pasta,
            @Value("${buffet.backup.horas-maximas:26}") long horasMaximas,
            Clock relogio) {
        this.pasta = pasta;
        this.maximo = Duration.ofHours(horasMaximas);
        this.relogio = relogio;
    }

    @Override
    public Health health() {
        if (pasta.isBlank()) {
            return Health.up().withDetail("configurado", false).build();
        }
        Optional<Path> ultimo = ultimo(Path.of(pasta));
        if (ultimo.isEmpty()) {
            return Health.status(ALERTA)
                    .withDetail("pasta", pasta)
                    .withDetail("motivo", "nenhum backup encontrado")
                    .build();
        }
        Instant quando = modificado(ultimo.get());
        Duration idade = Duration.between(quando, relogio.instant());
        Health.Builder saude = idade.compareTo(maximo) > 0 ? Health.status(ALERTA) : Health.up();
        return saude.withDetail("ultimo", ultimo.get().getFileName().toString())
                .withDetail("em", quando.toString())
                .withDetail("horas", idade.toHours())
                .build();
    }

    private static Optional<Path> ultimo(Path pasta) {
        if (!Files.isDirectory(pasta)) {
            return Optional.empty();
        }
        try (Stream<Path> arquivos = Files.list(pasta)) {
            return arquivos.filter(p -> p.getFileName().toString().endsWith(".dump"))
                    .max(Comparator.comparing(SaudeDoBackup::modificado));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private static Instant modificado(Path arquivo) {
        try {
            return Files.getLastModifiedTime(arquivo).toInstant();
        } catch (IOException e) {
            return FileTime.fromMillis(0).toInstant();
        }
    }
}
