package com.suxberger.erp.servidor.acesso;

import static com.suxberger.erp.servidor.acesso.PapeisEOperadoresIT.codigo;
import static com.suxberger.erp.servidor.suporte.TesteDeIntegracao.SENHA_INSTALACAO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.ParearTerminal;
import com.suxberger.erp.contrato.acesso.TerminalCadastrado;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.terminal.PareamentoService;
import com.suxberger.erp.servidor.acesso.terminal.TerminalRepository;
import com.suxberger.erp.servidor.acesso.terminal.TerminalService;
import com.suxberger.erp.servidor.suporte.DadosDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

@TesteDeIntegracao
class PareamentoIT {

    @Autowired
    private PareamentoService pareamento;

    @Autowired
    private com.suxberger.erp.servidor.acesso.licenca.ServicoDeLicenca licenca;

    @Autowired
    private TerminalService terminais;

    @Autowired
    private TerminalRepository repositorio;

    @Test
    void tecnicoPareiaComASenhaDeInstalacaoEAChaveAutentica() {
        CredenciaisTerminal credenciais = parear(SENHA_INSTALACAO, "Caixa 1", null, origem());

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
    void senhaErradaEhRecusadaENaoCriaTerminal() {
        long antes = repositorio.count();

        assertThatThrownBy(() -> parear("chute", "Caixa", null, origem()))
                .satisfies(codigo(CodigoErro.SENHA_INSTALACAO_INVALIDA));
        assertThat(repositorio.count()).isEqualTo(antes);
    }

    @Test
    void cincoSenhasErradasBloqueiamAOrigemMesmoComASenhaCerta() {
        String origem = origem();
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> parear("chute", "Caixa", null, origem)).isNotNull();
        }

        assertThatThrownBy(() -> parear(SENHA_INSTALACAO, "Caixa", null, origem))
                .satisfies(codigo(CodigoErro.INSTALACAO_BLOQUEADA));
        assertThat(parear(SENHA_INSTALACAO, "Caixa", null, origem()).nome())
                .as("outra máquina não é afetada")
                .isEqualTo("Caixa");
    }

    @Test
    void terminalNovoExigeNome() {
        assertThatThrownBy(() -> parear(SENHA_INSTALACAO, " ", null, origem()))
                .satisfies(codigo(CodigoErro.REQUISICAO_INVALIDA));
    }

    @Test
    void listaDeTerminaisParaSubstituirExigeASenha() {
        CredenciaisTerminal caixa = parear(SENHA_INSTALACAO, DadosDeTeste.nomeUnico("Caixa"), null, origem());

        assertThat(pareamento.terminais(SENHA_INSTALACAO, origem()))
                .extracting(TerminalCadastrado::id)
                .contains(caixa.terminalId());
        assertThatThrownBy(() -> pareamento.terminais("chute", origem()))
                .satisfies(codigo(CodigoErro.SENHA_INSTALACAO_INVALIDA));
    }

    @Test
    void substituirMaquinaMantemOTerminalETrocaSoAChave() {
        CredenciaisTerminal antigo = parear(SENHA_INSTALACAO, "Caixa 5", null, origem());

        CredenciaisTerminal novo = parear(SENHA_INSTALACAO, null, antigo.terminalId(), origem());

        assertThat(novo.terminalId()).isEqualTo(antigo.terminalId());
        assertThat(novo.nome()).isEqualTo("Caixa 5");
        assertThat(terminais.autenticar(novo.terminalId(), novo.chave())).isPresent();
        assertThat(terminais.autenticar(antigo.terminalId(), antigo.chave())).isEmpty();
    }

    @Test
    void licencaLimitaOsTerminaisNovosMasNaoASubstituicao() {
        CredenciaisTerminal existente = parear(SENHA_INSTALACAO, "Balança", null, origem());
        int limite = (int) repositorio.countByAtivoTrue();
        ReflectionTestUtils.setField(licenca, "maximoSemLicenca", limite);
        try {
            assertThatThrownBy(() -> parear(SENHA_INSTALACAO, "Caixa extra", null, origem()))
                    .satisfies(codigo(CodigoErro.LIMITE_DE_TERMINAIS));
            assertThat(parear(SENHA_INSTALACAO, null, existente.terminalId(), origem())
                            .terminalId())
                    .isEqualTo(existente.terminalId());
        } finally {
            ReflectionTestUtils.setField(licenca, "maximoSemLicenca", 0);
        }
    }

    @Test
    void servidorInstaladoSemSenhaNaoPareia() {
        ReflectionTestUtils.setField(pareamento, "senhaInstalacao", "");
        try {
            assertThatThrownBy(() -> parear("", "Caixa", null, origem()))
                    .satisfies(codigo(CodigoErro.PAREAMENTO_DESATIVADO));
        } finally {
            ReflectionTestUtils.setField(pareamento, "senhaInstalacao", SENHA_INSTALACAO);
        }
    }

    private CredenciaisTerminal parear(String senha, String nome, UUID substituir, String origem) {
        return pareamento.parear(new ParearTerminal(senha, nome, substituir, "1.0.0"), origem);
    }

    /** Cada teste simula uma máquina diferente, para o bloqueio de um não afetar os outros. */
    private static String origem() {
        return "10.0.0." + UUID.randomUUID();
    }
}
