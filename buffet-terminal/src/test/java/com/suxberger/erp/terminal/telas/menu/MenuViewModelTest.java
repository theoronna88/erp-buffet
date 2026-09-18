package com.suxberger.erp.terminal.telas.menu;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.terminal.navegacao.Modulo;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MenuViewModelTest {

    private static final Set<Permissao> BALANCA = Set.of(Permissao.OPERAR_BALANCA, Permissao.LANCAR_ITEM);
    private static final Set<Permissao> CAIXA =
            Set.of(Permissao.LANCAR_ITEM, Permissao.FECHAR_COMANDA, Permissao.OPERAR_CAIXA);
    private static final Set<Permissao> GERENTE = EnumSet.allOf(Permissao.class);
    private static final Set<Permissao> SUPORTE = Set.of(
            Permissao.CONFIGURAR_TERMINAIS,
            Permissao.TESTAR_HARDWARE,
            Permissao.GERENCIAR_OPERADORES,
            Permissao.VER_RELATORIOS);

    @Test
    void mesmoAplicativoLoginsDiferentesMenusDiferentes() {
        assertThat(MenuViewModel.modulosPara(BALANCA)).containsExactly(Modulo.PESAGEM);
        assertThat(MenuViewModel.modulosPara(CAIXA)).containsExactly(Modulo.CAIXA);
        assertThat(MenuViewModel.modulosPara(GERENTE)).containsExactly(Modulo.values());
        assertThat(MenuViewModel.modulosPara(SUPORTE))
                .containsExactly(Modulo.RELATORIOS, Modulo.OPERADORES, Modulo.TERMINAIS);
    }

    @Test
    void quemTemUmModuloSoVaiDiretoParaEle() {
        assertThat(MenuViewModel.destinoAposLogin(BALANCA, TelaInicial.CAIXA)).contains(Modulo.PESAGEM);
    }

    @Test
    void telaInicialDoTerminalEhAtalhoSeOOperadorPuder() {
        assertThat(MenuViewModel.destinoAposLogin(GERENTE, TelaInicial.BALANCA)).contains(Modulo.PESAGEM);
        assertThat(MenuViewModel.destinoAposLogin(GERENTE, TelaInicial.MENU)).isEmpty();
        assertThat(MenuViewModel.destinoAposLogin(SUPORTE, TelaInicial.CAIXA))
                .as("sem permissão de caixa: vai ao menu")
                .isEmpty();
    }
}
