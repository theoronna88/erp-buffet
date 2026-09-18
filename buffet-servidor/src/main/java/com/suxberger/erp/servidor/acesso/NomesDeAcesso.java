package com.suxberger.erp.servidor.acesso;

import java.util.UUID;

/** Nomes para exibição (listas e relatórios de outros módulos). Id desconhecido vira "—". */
public interface NomesDeAcesso {

    String operador(UUID id);

    String terminal(UUID id);
}
