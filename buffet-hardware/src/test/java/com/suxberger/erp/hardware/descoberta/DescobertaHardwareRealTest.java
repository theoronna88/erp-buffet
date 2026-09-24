package com.suxberger.erp.hardware.descoberta;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DescobertaHardwareRealTest {

    /** O conteúdo depende da máquina; o que importa é não falhar, mesmo sem portas nem impressoras. */
    @Test
    void listaSemFalharEmQualquerMaquina() {
        HardwareEncontrado encontrado = new DescobertaHardwareReal().descobrir();

        assertThat(encontrado.portasSeriais()).doesNotContainNull().doesNotHaveDuplicates();
        assertThat(encontrado.impressorasDoSistema()).doesNotContainNull().doesNotHaveDuplicates();
    }
}
