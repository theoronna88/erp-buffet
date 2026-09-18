package com.suxberger.erp.terminal.telas.operadores;

import com.suxberger.erp.contrato.acesso.Operador;
import com.suxberger.erp.contrato.acesso.Papel;
import com.suxberger.erp.contrato.acesso.SalvarOperador;
import com.suxberger.erp.contrato.acesso.SalvarPapel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Operadores e papéis (bloqueante: fora da thread do JavaFX). */
public interface ServicoDeOperadores {

    List<Operador> operadores();

    Operador salvarOperador(Optional<UUID> id, SalvarOperador dados);

    List<Papel> papeis();

    Papel salvarPapel(Optional<UUID> id, SalvarPapel dados);

    void excluirPapel(UUID id);
}
