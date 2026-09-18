/**
 * Relatórios de vendas, de produção e de CMV (somente leitura).
 *
 * <p><b>Exceção declarada à regra de fronteiras</b> (seção 8.2, regra 5 do plano): este módulo lê por SQL as tabelas
 * de {@code vendas}, {@code producao}, {@code acesso} e {@code plataforma} (auditoria), sem passar pelas APIs deles, porque só consulta e
 * nunca altera nada. Em código Java, depende só do que a lista abaixo permite.
 *
 * <p>Fase: 4. O pacote raiz é a API pública do módulo; subpacotes são internos.
 */
@ApplicationModule(
        displayName = "Relatórios",
        allowedDependencies = {"acesso", "plataforma"})
package com.suxberger.erp.servidor.relatorios;

import org.springframework.modulith.ApplicationModule;
