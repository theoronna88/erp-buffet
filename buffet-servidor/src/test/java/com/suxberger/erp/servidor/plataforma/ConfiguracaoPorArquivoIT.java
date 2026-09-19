package com.suxberger.erp.servidor.plataforma;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.test.context.TestPropertySource;

/** O servidor instalado lê o {@code servidor.properties} indicado em {@code buffet.config}, que vale mais que os padrões. */
@TesteDeIntegracao
@TestPropertySource(properties = "buffet.config=target/test-classes/servidor-de-teste.properties")
class ConfiguracaoPorArquivoIT {

    @Autowired
    private Environment ambiente;

    @Test
    void valoresDoArquivoSubstituemOsPadroes() {
        assertThat(ambiente.getProperty("buffet.licenca.maximo-terminais")).isEqualTo("7");
        assertThat(ambiente.getProperty("buffet.fuso-horario")).isEqualTo("America/Manaus");
    }
}
