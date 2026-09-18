package com.suxberger.erp.servidor.fiscal.interno;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface DocumentoFiscalRepository extends JpaRepository<DocumentoFiscal, UUID> {

    Optional<DocumentoFiscal> findByComandaIdAndFechamento(UUID comandaId, int fechamento);

    /**
     * Cria o documento pendente deste fechamento da comanda, se ainda não existir. Devolve 0 quando outro
     * processamento (reenvio do evento, ou a reabertura que chegou antes) já o criou.
     */
    @Modifying
    @Query(value = """
                    INSERT INTO fiscal_documento (id, comanda_id, fechamento, numero_comanda, tipo, status,
                        documento_consumidor, total, versao, criado_em, atualizado_em)
                    VALUES (:id, :comanda, :fechamento, :numero, :tipo, 'PENDENTE', :documento, :total, 0, now(), now())
                    ON CONFLICT (comanda_id, fechamento) DO NOTHING
                    """, nativeQuery = true)
    int criarPendente(
            UUID id, UUID comanda, int fechamento, int numero, String tipo, String documento, BigDecimal total);
}
