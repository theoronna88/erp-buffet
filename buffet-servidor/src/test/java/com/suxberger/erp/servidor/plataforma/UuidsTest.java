package com.suxberger.erp.servidor.plataforma;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UuidsTest {

    @Test
    void geraVersao7ComVarianteRfc() {
        UUID id = Uuids.novo();

        assertThat(id.version()).isEqualTo(7);
        assertThat(id.variant()).isEqualTo(2);
    }

    @Test
    void os48BitsAltosSaoOInstanteEmMilissegundos() {
        long instante = 1_789_000_000_123L;

        UUID id = Uuids.v7(instante);

        assertThat(id.getMostSignificantBits() >>> 16).isEqualTo(instante);
    }

    @Test
    void idsDeMilissegundosDiferentesSaoOrdenadosPeloTempo() {
        UUID antes = Uuids.v7(1_000L);
        UUID depois = Uuids.v7(1_001L);

        assertThat(antes.toString()).isLessThan(depois.toString());
    }

    @Test
    void naoRepete() {
        Set<UUID> ids = new HashSet<>();
        for (int i = 0; i < 100_000; i++) {
            ids.add(Uuids.novo());
        }
        assertThat(ids).hasSize(100_000);
    }
}
