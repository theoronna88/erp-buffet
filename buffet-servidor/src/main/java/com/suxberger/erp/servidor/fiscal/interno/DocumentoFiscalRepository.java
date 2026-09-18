package com.suxberger.erp.servidor.fiscal.interno;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface DocumentoFiscalRepository extends JpaRepository<DocumentoFiscal, UUID> {

    Optional<DocumentoFiscal> findByComandaId(UUID comandaId);

    /**
     * Cria o documento pendente da comanda, se ainda não existir. Devolve 0 quando outro processamento do mesmo
     * evento (reenvio) já o criou.
     */
    @Modifying
    @Query(value = """
                    INSERT INTO fiscal_documento (id, comanda_id, numero_comanda, tipo, status, documento_consumidor,
                        total, versao, criado_em, atualizado_em)
                    VALUES (:id, :comanda, :numero, :tipo, 'PENDENTE', :documento, :total, 0, now(), now())
                    ON CONFLICT (comanda_id) DO NOTHING
                    """, nativeQuery = true)
    int criarPendente(UUID id, UUID comanda, int numero, String tipo, String documento, BigDecimal total);
}
