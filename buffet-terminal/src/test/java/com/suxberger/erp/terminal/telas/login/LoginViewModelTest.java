package com.suxberger.erp.terminal.telas.login;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.Sessao;
import com.suxberger.erp.terminal.Fixtures;
import com.suxberger.erp.terminal.sessao.ServicoDeSessao;
import com.suxberger.erp.terminal.sessao.SessaoOperador;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LoginViewModelTest {

    private final List<String> pinsEnviados = new ArrayList<>();
    private final List<Sessao> entradas = new ArrayList<>();
    private final SessaoOperador sessao = new SessaoOperador();
    private RuntimeException falha;

    private final ServicoDeSessao servico = new ServicoDeSessao() {
        @Override
        public Sessao entrar(String pin) {
            pinsEnviados.add(pin);
            if (falha != null) {
                throw falha;
            }
            return Fixtures.sessao("Ana", Permissao.OPERAR_BALANCA);
        }

        @Override
        public Sessao atual() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void sair() {}
    };

    private final LoginViewModel modelo =
            new LoginViewModel(servico, sessao, Tarefas.sincronas(), TratamentoDeErros.soMensagens(), entradas::add);

    @Test
    void digitosFormamOPinMascaradoAte6() {
        "12345678".chars().forEach(c -> modelo.teclar((char) c));
        modelo.teclar('x');

        assertThat(modelo.pin()).isEqualTo("123456");
        assertThat(modelo.pinMascarado().get()).isEqualTo("●●●●●●");
        modelo.apagar();
        assertThat(modelo.pin()).isEqualTo("12345");
    }

    @Test
    void pinCurtoNaoVaiAoServidor() {
        digitar("12");

        modelo.entrar();

        assertThat(pinsEnviados).isEmpty();
        assertThat(modelo.mensagemProperty().get()).contains("4 a 6");
    }

    @Test
    void loginCertoIniciaASessaoEAvisaQuemNavega() {
        digitar("1111");

        modelo.entrar();

        assertThat(pinsEnviados).containsExactly("1111");
        assertThat(sessao.logado()).isTrue();
        assertThat(sessao.token()).hasValue("token-Ana");
        assertThat(entradas).hasSize(1);
        assertThat(modelo.pin()).isEmpty();
    }

    @Test
    void pinErradoMostraMensagemELimpaOPin() {
        falha = Fixtures.erro("PIN_INVALIDO", 401);
        digitar("9999");

        modelo.entrar();

        assertThat(sessao.logado()).isFalse();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("PIN não reconhecido.");
        assertThat(modelo.pin()).isEmpty();
        assertThat(modelo.ocupadoProperty().get()).isFalse();
    }

    @Test
    void loginBloqueadoMostraODetalheDoServidor() {
        falha = Fixtures.erro("LOGIN_BLOQUEADO", 429);
        digitar("9999");

        modelo.entrar();

        assertThat(modelo.mensagemProperty().get()).isEqualTo("detalhe LOGIN_BLOQUEADO");
    }

    private void digitar(String pin) {
        pin.chars().forEach(c -> modelo.teclar((char) c));
    }
}
