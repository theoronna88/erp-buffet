package com.suxberger.erp.terminal.telas.menu;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.terminal.navegacao.Modulo;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** O que o operador vê depende do login, não da máquina (decisão D15). */
public final class MenuViewModel {

    private MenuViewModel() {}

    public static List<Modulo> modulosPara(Set<Permissao> permissoes) {
        return Arrays.stream(Modulo.values())
                .filter(m -> m.liberadoPara(permissoes))
                .toList();
    }

    /**
     * Para onde ir depois do login: direto ao único módulo liberado, ou à tela inicial do terminal se o operador tiver
     * permissão para ela; senão, o menu (vazio).
     */
    public static Optional<Modulo> destinoAposLogin(Set<Permissao> permissoes, TelaInicial telaInicial) {
        List<Modulo> liberados = modulosPara(permissoes);
        if (liberados.size() == 1) {
            return Optional.of(liberados.getFirst());
        }
        Optional<Modulo> atalho =
                switch (telaInicial) {
                    case BALANCA -> Optional.of(Modulo.PESAGEM);
                    case CAIXA -> Optional.of(Modulo.CAIXA);
                    case MENU -> Optional.empty();
                };
        return atalho.filter(liberados::contains);
    }
}
