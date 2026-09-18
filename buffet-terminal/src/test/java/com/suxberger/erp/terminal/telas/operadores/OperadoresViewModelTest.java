package com.suxberger.erp.terminal.telas.operadores;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.Operador;
import com.suxberger.erp.contrato.acesso.Papel;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.SalvarOperador;
import com.suxberger.erp.contrato.acesso.SalvarPapel;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OperadoresViewModelTest {

    private static final Papel CAIXA =
            new Papel(UUID.randomUUID(), "Caixa", Set.of(Permissao.OPERAR_CAIXA, Permissao.FECHAR_COMANDA), true);
    private static final Papel SUPORTE =
            new Papel(UUID.randomUUID(), "Suporte", Set.of(Permissao.CONFIGURAR_TERMINAIS), true);
    private static final Operador CARLOS = new Operador(UUID.randomUUID(), "Carlos", true, Set.of(CAIXA.id()));
    private static final Operador SERGIO = new Operador(UUID.randomUUID(), "Sérgio", true, Set.of(SUPORTE.id()));

    private final List<Object> salvos = new ArrayList<>();

    private final ServicoDeOperadores servico = new ServicoDeOperadores() {
        @Override
        public List<Operador> operadores() {
            return List.of(CARLOS, SERGIO);
        }

        @Override
        public Operador salvarOperador(Optional<UUID> id, SalvarOperador dados) {
            salvos.add(dados);
            return new Operador(id.orElseGet(UUID::randomUUID), dados.nome(), dados.ativo(), dados.papeis());
        }

        @Override
        public List<Papel> papeis() {
            return List.of(CAIXA, SUPORTE);
        }

        @Override
        public Papel salvarPapel(Optional<UUID> id, SalvarPapel dados) {
            salvos.add(dados);
            return new Papel(id.orElseGet(UUID::randomUUID), dados.nome(), dados.permissoes(), false);
        }

        @Override
        public void excluirPapel(UUID id) {
            salvos.add("excluir " + id);
        }
    };

    /** Um gerente: tudo menos as permissões do técnico. */
    private final Set<Permissao> doGerente =
            EnumSet.complementOf(EnumSet.of(Permissao.CONFIGURAR_TERMINAIS, Permissao.TESTAR_HARDWARE));

    private final OperadoresViewModel modelo =
            new OperadoresViewModel(servico, Tarefas.sincronas(), TratamentoDeErros.soMensagens(), doGerente::contains);

    @Test
    void carregaEMostraOsPapeisDeCadaOperador() {
        modelo.carregar();

        assertThat(modelo.operadores()).containsExactly(CARLOS, SERGIO);
        assertThat(modelo.nomesDosPapeis(CARLOS)).isEqualTo("Caixa");
    }

    @Test
    void gerenteNaoConcedeNemAlteraOQueEhDoTecnico() {
        modelo.carregar();

        assertThat(modelo.podeConceder(CAIXA)).isTrue();
        assertThat(modelo.podeConceder(SUPORTE)).isFalse();
        assertThat(modelo.podeConceder(Permissao.CONFIGURAR_TERMINAIS)).isFalse();
        assertThat(modelo.podeAlterar(CARLOS)).isTrue();
        assertThat(modelo.podeAlterar(SERGIO)).isFalse();
    }

    @Test
    void novoOperadorExigePinValido() {
        modelo.salvarOperador(Optional.empty(), "Ana", "", true, Set.of(CAIXA.id()));
        assertThat(modelo.mensagemProperty().get()).isEqualTo("Informe o PIN do novo operador.");

        modelo.salvarOperador(Optional.empty(), "Ana", "12a4", true, Set.of(CAIXA.id()));
        assertThat(modelo.mensagemProperty().get()).isEqualTo("O PIN deve ter de 4 a 6 dígitos.");

        modelo.salvarOperador(Optional.empty(), "Ana", "5678", true, Set.of());
        assertThat(modelo.mensagemProperty().get()).isEqualTo("Escolha ao menos um papel.");

        assertThat(salvos).isEmpty();

        modelo.salvarOperador(Optional.empty(), " Ana ", "5678", true, Set.of(CAIXA.id()));
        assertThat(salvos).containsExactly(new SalvarOperador("Ana", "5678", true, Set.of(CAIXA.id())));
    }

    @Test
    void edicaoComPinEmBrancoMantemOPinAtual() {
        modelo.salvarOperador(Optional.of(CARLOS.id()), "Carlos", "  ", false, Set.of(CAIXA.id()));

        assertThat(salvos).containsExactly(new SalvarOperador("Carlos", null, false, Set.of(CAIXA.id())));
    }

    @Test
    void salvaPapelComAsPermissoesEscolhidas() {
        modelo.salvarPapel(Optional.empty(), "Caixa sênior", Set.of(Permissao.OPERAR_CAIXA, Permissao.DAR_DESCONTO));

        assertThat(salvos)
                .containsExactly(
                        new SalvarPapel("Caixa sênior", Set.of(Permissao.OPERAR_CAIXA, Permissao.DAR_DESCONTO)));
        assertThat(modelo.mensagemProperty().get()).contains("salvo");
    }

    @Test
    void semPermissaoDeOperadoresNaoBuscaALista() {
        OperadoresViewModel soPapeis = new OperadoresViewModel(
                servico, Tarefas.sincronas(), TratamentoDeErros.soMensagens(), Permissao.GERENCIAR_PAPEIS::equals);

        soPapeis.carregar();

        assertThat(soPapeis.operadores()).isEmpty();
        assertThat(soPapeis.papeis()).containsExactly(CAIXA, SUPORTE);
        assertThat(soPapeis.podeCadastrarOperadores()).isFalse();
    }
}
