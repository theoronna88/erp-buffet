package com.suxberger.erp.terminal;

import com.suxberger.erp.contrato.acesso.OperadorResumo;
import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.acesso.Sessao;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.terminal.api.ErroApiException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Objetos de teste comuns. */
public final class Fixtures {

    private Fixtures() {}

    public static Sessao sessao(String nome, Permissao... permissoes) {
        return new Sessao(
                "token-" + nome,
                Instant.parse("2026-09-18T12:00:00Z"),
                new OperadorResumo(UUID.randomUUID(), nome),
                Set.of(permissoes));
    }

    public static ErroApiException erro(String codigo, int status) {
        return new ErroApiException(new ProblemaApi(null, null, status, "detalhe " + codigo, null, codigo, List.of()));
    }
}
