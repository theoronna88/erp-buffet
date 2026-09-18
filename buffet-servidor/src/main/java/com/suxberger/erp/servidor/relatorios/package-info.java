/**
 * Consultas somente leitura (vendas do dia, por forma de pagamento, por operador). Única exceção autorizada a ler tabelas de outros módulos via SQL.
 *
 * <p>Fase: 4. O pacote raiz é a API pública do módulo; subpacotes são internos (seção 8.2 do plano).
 */
@ApplicationModule(displayName = "Relatórios")
package com.suxberger.erp.servidor.relatorios;

import org.springframework.modulith.ApplicationModule;
