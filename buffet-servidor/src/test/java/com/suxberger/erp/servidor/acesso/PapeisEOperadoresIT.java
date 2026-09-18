package com.suxberger.erp.servidor.acesso;

import static com.suxberger.erp.servidor.suporte.DadosDeTeste.nomeUnico;
import static com.suxberger.erp.servidor.suporte.DadosDeTeste.pinUnico;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.suxberger.erp.contrato.acesso.Operador;
import com.suxberger.erp.contrato.acesso.Papel;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.SalvarOperador;
import com.suxberger.erp.contrato.acesso.SalvarPapel;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.operador.OperadorService;
import com.suxberger.erp.servidor.acesso.papel.PapelService;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@TesteDeIntegracao
class PapeisEOperadoresIT {

    static final UUID BALANCA = UUID.fromString("01920000-0000-7000-8000-000000000001");
    static final UUID GERENTE = UUID.fromString("01920000-0000-7000-8000-000000000003");
    static final UUID SUPORTE = UUID.fromString("01920000-0000-7000-8000-000000000004");

    @Autowired
    private PapelService papeis;

    @Autowired
    private OperadorService operadores;

    @Test
    void papeisPadraoExistemETerminaisEHardwareSaoSoDoTecnico() {
        assertThat(papeis.listar())
                .extracting(Papel::nome)
                .contains("Balança", "Caixa", "Gerente", "Suporte", "Cozinha");
        Set<Permissao> doTecnico = Set.of(Permissao.CONFIGURAR_TERMINAIS, Permissao.TESTAR_HARDWARE);
        assertThat(papeis.permissoesDe(Set.of(GERENTE)))
                .containsExactlyInAnyOrderElementsOf(java.util.Arrays.stream(Permissao.values())
                        .filter(p -> !doTecnico.contains(p))
                        .toList());
        assertThat(papeis.permissoesDe(Set.of(SUPORTE))).containsAll(doTecnico);
        assertThat(papeis.permissoesDe(Set.of(UUID.fromString("01920000-0000-7000-8000-000000000005"))))
                .as("Cozinha")
                .containsExactly(Permissao.REGISTRAR_PRODUCAO);
        assertThat(papeis.permissoesDe(Set.of(BALANCA)))
                .containsExactlyInAnyOrder(Permissao.OPERAR_BALANCA, Permissao.LANCAR_ITEM);
    }

    @Test
    void permissoesEfetivasSaoAUniaoDosPapeis() {
        Papel sobremesas = papeis.criar(new SalvarPapel(nomeUnico("Sobremesas"), Set.of(Permissao.DAR_DESCONTO)));

        assertThat(papeis.permissoesDe(Set.of(BALANCA, sobremesas.id())))
                .containsExactlyInAnyOrder(Permissao.OPERAR_BALANCA, Permissao.LANCAR_ITEM, Permissao.DAR_DESCONTO);
    }

    @Test
    void papelDeSistemaNaoPodeSerExcluido() {
        assertThatThrownBy(() -> papeis.excluir(BALANCA)).satisfies(codigo(CodigoErro.PAPEL_DE_SISTEMA));
    }

    @Test
    void papelEmUsoNaoPodeSerExcluido() {
        Papel papel = papeis.criar(new SalvarPapel(nomeUnico("Temporário"), Set.of()));
        operadores.criar(new SalvarOperador("Ana", pinUnico(), true, Set.of(papel.id())));

        assertThatThrownBy(() -> papeis.excluir(papel.id())).satisfies(codigo(CodigoErro.PAPEL_EM_USO));
    }

    @Test
    void operadorEhEncontradoPeloPinQueFicaGuardadoComHash() {
        String pin = pinUnico();
        Operador criado = operadores.criar(new SalvarOperador("Bruno", pin, true, Set.of(BALANCA)));

        assertThat(operadores.porPin(pin)).hasValueSatisfying(o -> {
            assertThat(o.getId()).isEqualTo(criado.id());
            assertThat(o.getPinHash()).isNotEqualTo(pin).startsWith("$2");
        });
    }

    @Test
    void pinRepetidoEntreAtivosEhRecusado() {
        String pin = pinUnico();
        operadores.criar(new SalvarOperador("Carla", pin, true, Set.of(BALANCA)));

        assertThatThrownBy(() -> operadores.criar(new SalvarOperador("Davi", pin, true, Set.of(BALANCA))))
                .satisfies(codigo(CodigoErro.PIN_EM_USO));
    }

    @Test
    void operadorInativoNaoEntraPeloPin() {
        String pin = pinUnico();
        Operador criado = operadores.criar(new SalvarOperador("Eva", pin, true, Set.of(BALANCA)));

        operadores.alterar(criado.id(), new SalvarOperador("Eva", null, false, Set.of(BALANCA)));

        assertThat(operadores.porPin(pin)).isEmpty();
    }

    static java.util.function.Consumer<Throwable> codigo(CodigoErro esperado) {
        return erro -> assertThat(erro)
                .isInstanceOfSatisfying(
                        ErroNegocioException.class, e -> assertThat(e.codigo()).isEqualTo(esperado));
    }
}
