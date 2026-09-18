package com.suxberger.erp.servidor.suporte;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.acesso.SemOperador;
import com.suxberger.erp.servidor.acesso.operador.OperadorService;
import com.suxberger.erp.servidor.acesso.sessao.SessaoService;
import com.suxberger.erp.servidor.acesso.terminal.PareamentoService;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints de eco sob {@code /api/v1/teste}, que passam pela segurança real da API, para testar autenticação,
 * sessão e permissões sem depender de um módulo de negócio.
 */
@TestConfiguration(proxyBeanMethods = false)
public class ApiDeTesteConfig {

    @Bean
    AcessosDeTeste acessosDeTeste(PareamentoService pareamento, OperadorService operadores, SessaoService sessoes) {
        return new AcessosDeTeste(pareamento, operadores, sessoes);
    }

    /** Encontrado pela varredura de componentes (fica disponível em todos os contextos de teste). */
    @RestController
    static class EcoController {

        private final AcessoApi acesso;

        EcoController(AcessoApi acesso) {
            this.acesso = acesso;
        }

        @GetMapping("/api/v1/teste/terminal")
        @SemOperador
        Map<String, Object> terminal() {
            return Map.of("terminalId", acesso.terminalAtual());
        }

        @GetMapping("/api/v1/teste/operador")
        Map<String, Object> operador() {
            return Map.of(
                    "operadorId",
                    acesso.operadorAtual().map(Object::toString).orElse(""),
                    "permissoes",
                    acesso.permissoesAtuais());
        }

        @PostMapping("/api/v1/teste/restrito")
        @ExigePermissao(value = Permissao.CANCELAR_ITEM, permiteAutorizacao = true)
        Map<String, Object> restrito() {
            return Map.of(
                    "operadorId",
                    acesso.operadorAtual().map(Object::toString).orElse(""),
                    "autorizadorId",
                    acesso.autorizador().map(Object::toString).orElse(""));
        }
    }
}
