package com.suxberger.erp.servidor.plataforma;

/**
 * Informa a {@link Autoria} da requisição atual. Implementada pelo módulo {@code acesso}, que conhece terminais e
 * sessões; sem ela, a autoria é anônima.
 */
@FunctionalInterface
public interface FonteDeAutoria {

    Autoria atual();
}
