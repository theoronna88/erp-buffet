package com.suxberger.erp.servidor.acesso.licenca;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.licenca.InstalarLicenca;
import com.suxberger.erp.contrato.licenca.SituacaoLicenca;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.acesso.LiberadoSemLicenca;
import com.suxberger.erp.servidor.acesso.SemOperador;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/licenca")
@LiberadoSemLicenca
class LicencaController {

    private final ServicoDeLicenca licencas;
    private final AcessoApi acesso;

    LicencaController(ServicoDeLicenca licencas, AcessoApi acesso) {
        this.licencas = licencas;
        this.acesso = acesso;
    }

    /** Qualquer terminal pareado consulta, com ou sem operador (para avisar ou mostrar o bloqueio). */
    @GetMapping
    @SemOperador
    SituacaoLicenca situacao() {
        return licencas.situacao();
    }

    /**
     * Instala a licença nova. Mesmo sem operador logado (com tudo bloqueado), com o PIN de quem pode: suporte ou
     * gerência.
     */
    @PostMapping
    @SemOperador
    @ExigePermissao(
            value = {Permissao.CONFIGURAR_TERMINAIS, Permissao.GERENCIAR_OPERADORES},
            permiteAutorizacao = true)
    SituacaoLicenca instalar(@Valid @RequestBody InstalarLicenca licenca) {
        return licencas.instalar(licenca.conteudo(), acesso.autorizador().or(acesso::operadorAtual));
    }
}
