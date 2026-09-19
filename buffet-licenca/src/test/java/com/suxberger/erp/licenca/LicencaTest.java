package com.suxberger.erp.licenca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.LocalDate;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LicencaTest {

    private static final KeyPair EMPRESA = Chaves.gerarPar();
    private static final Licenca LICENCA = new Licenca(
            UUID.randomUUID(), "Buffet da Ana", 4, LocalDate.of(2026, 10, 31), 5, LocalDate.of(2026, 9, 19));

    @Test
    void emitidaPelaEmpresaELidaComAChavePublica() {
        String arquivo = ArquivoDeLicenca.emitir(LICENCA, EMPRESA.getPrivate());

        assertThat(ArquivoDeLicenca.ler(arquivo + "\n", EMPRESA.getPublic())).isEqualTo(LICENCA);
    }

    @Test
    void alterarOsDadosInvalidaAAssinatura() {
        String arquivo = ArquivoDeLicenca.emitir(LICENCA, EMPRESA.getPrivate());
        String dados = new String(
                Base64.getUrlDecoder().decode(arquivo.substring(0, arquivo.indexOf('.'))), StandardCharsets.UTF_8);
        String adulterado = Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString(
                                dados.replace("terminais=4", "terminais=40").getBytes(StandardCharsets.UTF_8))
                + arquivo.substring(arquivo.indexOf('.'));

        assertThatThrownBy(() -> ArquivoDeLicenca.ler(adulterado, EMPRESA.getPublic()))
                .isInstanceOf(LicencaInvalida.class)
                .hasMessageContaining("assinatura");
    }

    @Test
    void assinadaPorOutraChaveNaoVale() {
        String arquivo = ArquivoDeLicenca.emitir(LICENCA, Chaves.gerarPar().getPrivate());

        assertThatThrownBy(() -> ArquivoDeLicenca.ler(arquivo, EMPRESA.getPublic()))
                .isInstanceOf(LicencaInvalida.class);
        assertThatThrownBy(() -> ArquivoDeLicenca.ler("qualquer coisa", EMPRESA.getPublic()))
                .hasMessage("O arquivo não é uma licença do ERP Buffet.");
    }

    @Test
    void situacaoAoLongoDoTempo() {
        // Vale até 31/10, aviso a partir de 25/10, carência de 5 dias, bloqueio em 06/11.
        assertThat(LICENCA.situacao(LocalDate.of(2026, 10, 24))).isEqualTo(Licenca.Situacao.VALIDA);
        assertThat(LICENCA.situacao(LocalDate.of(2026, 10, 25))).isEqualTo(Licenca.Situacao.VENCENDO);
        assertThat(LICENCA.situacao(LocalDate.of(2026, 10, 31))).isEqualTo(Licenca.Situacao.VENCENDO);
        assertThat(LICENCA.situacao(LocalDate.of(2026, 11, 1))).isEqualTo(Licenca.Situacao.EM_CARENCIA);
        assertThat(LICENCA.situacao(LocalDate.of(2026, 11, 5))).isEqualTo(Licenca.Situacao.EM_CARENCIA);
        assertThat(LICENCA.situacao(LocalDate.of(2026, 11, 6))).isEqualTo(Licenca.Situacao.VENCIDA);
        assertThat(LICENCA.bloqueadaEm()).isEqualTo(LocalDate.of(2026, 11, 6));
    }

    @Test
    void semCarenciaBloqueiaNoDiaSeguinteAoVencimento() {
        Licenca semCarencia = new Licenca(UUID.randomUUID(), "X", 1, LocalDate.of(2026, 10, 31), 0, LocalDate.now());

        assertThat(semCarencia.situacao(LocalDate.of(2026, 10, 31))).isEqualTo(Licenca.Situacao.VENCENDO);
        assertThat(semCarencia.situacao(LocalDate.of(2026, 11, 1))).isEqualTo(Licenca.Situacao.VENCIDA);
    }

    @Test
    void chavesEmBase64IdaEVolta() {
        assertThat(Chaves.publica("# comentário\n" + Chaves.base64(EMPRESA.getPublic())))
                .isEqualTo(EMPRESA.getPublic());
        assertThat(Chaves.privada(Chaves.base64(EMPRESA.getPrivate()))).isEqualTo(EMPRESA.getPrivate());
    }
}
