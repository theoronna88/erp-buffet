package com.suxberger.erp.servidor.acesso;

import static com.suxberger.erp.servidor.acesso.PapeisEOperadoresIT.codigo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.acesso.CodigoPareamento;
import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.GerarCodigoPareamento;
import com.suxberger.erp.contrato.acesso.UsoDePareamento;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.terminal.PareamentoService;
import com.suxberger.erp.servidor.acesso.terminal.TerminalService;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@TesteDeIntegracao
class PareamentoIT {

    @Autowired
    private PareamentoService pareamento;

    @Autowired
    private TerminalService terminais;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void codigoRegistraUmTerminalNovoComChaveQueAutentica() {
        CodigoPareamento codigo = gerar("Caixa 1");

        CredenciaisTerminal credenciais = pareamento.usar(codigo.codigo(), new UsoDePareamento("1.0.0"));

        assertThat(credenciais.nome()).isEqualTo("Caixa 1");
        assertThat(terminais.autenticar(credenciais.terminalId(), credenciais.chave()))
                .hasValueSatisfying(t -> {
                    assertThat(t.getChaveHash()).isNotEqualTo(credenciais.chave());
                    assertThat(t.getVersaoApp()).isEqualTo("1.0.0");
                });
        assertThat(terminais.autenticar(credenciais.terminalId(), "chave-errada"))
                .isEmpty();
    }

    @Test
    void codigoDigitadoComEspacosHifensEMinusculasFunciona() {
        String codigo = gerar("Balança").codigo();
        String digitado = codigo.substring(0, 4).toLowerCase() + " - " + codigo.substring(4);

        assertThat(pareamento.usar(digitado, new UsoDePareamento("1.0.0")).nome())
                .isEqualTo("Balança");
    }

    @Test
    void codigoJaUsadoEhRecusado() {
        String codigo = gerar("Caixa 2").codigo();
        pareamento.usar(codigo, new UsoDePareamento("1.0.0"));

        assertThatThrownBy(() -> pareamento.usar(codigo, new UsoDePareamento("1.0.0")))
                .satisfies(codigo(CodigoErro.CODIGO_PAREAMENTO_INVALIDO));
    }

    @Test
    void codigoExpiradoEhRecusado() {
        String codigo = gerar("Caixa 3").codigo();
        jdbc.sql("UPDATE acesso_codigo_pareamento SET expira_em = now() - interval '1 minute' WHERE codigo = :c")
                .param("c", codigo)
                .update();

        assertThatThrownBy(() -> pareamento.usar(codigo, new UsoDePareamento("1.0.0")))
                .satisfies(codigo(CodigoErro.CODIGO_PAREAMENTO_INVALIDO));
    }

    @Test
    void terminalRevogadoNaoAutentica() {
        CredenciaisTerminal credenciais = pareamento.usar(gerar("Caixa 4").codigo(), new UsoDePareamento("1.0.0"));

        terminais.revogar(credenciais.terminalId());

        assertThat(terminais.autenticar(credenciais.terminalId(), credenciais.chave()))
                .isEmpty();
    }

    @Test
    void substituirMaquinaMantemOTerminalETrocaSoAChave() {
        CredenciaisTerminal antigo = pareamento.usar(gerar("Caixa 5").codigo(), new UsoDePareamento("1.0.0"));
        terminais.revogar(antigo.terminalId());

        CodigoPareamento codigo =
                pareamento.gerar(new GerarCodigoPareamento(null, antigo.terminalId()), Optional.empty());
        CredenciaisTerminal novo = pareamento.usar(codigo.codigo(), new UsoDePareamento("1.1.0"));

        assertThat(novo.terminalId()).isEqualTo(antigo.terminalId());
        assertThat(novo.nome()).isEqualTo("Caixa 5");
        assertThat(terminais.autenticar(novo.terminalId(), novo.chave())).isPresent();
        assertThat(terminais.autenticar(antigo.terminalId(), antigo.chave())).isEmpty();
    }

    private CodigoPareamento gerar(String nome) {
        return pareamento.gerar(new GerarCodigoPareamento(nome, null), Optional.empty());
    }
}
