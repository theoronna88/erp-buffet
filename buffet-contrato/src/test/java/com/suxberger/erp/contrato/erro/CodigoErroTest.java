package com.suxberger.erp.contrato.erro;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CodigoErroTest {

    @Test
    void statusConhecidoDevolveOCodigoGenerico() {
        assertThat(CodigoErro.paraStatus(401)).isEqualTo(CodigoErro.NAO_AUTENTICADO);
        assertThat(CodigoErro.paraStatus(409)).isEqualTo(CodigoErro.REGISTRO_ALTERADO);
    }

    @Test
    void statusSemCodigoCaiNoGenericoDaFaixa() {
        assertThat(CodigoErro.paraStatus(415)).isEqualTo(CodigoErro.REQUISICAO_INVALIDA);
        assertThat(CodigoErro.paraStatus(503)).isEqualTo(CodigoErro.ERRO_INTERNO);
    }
}
