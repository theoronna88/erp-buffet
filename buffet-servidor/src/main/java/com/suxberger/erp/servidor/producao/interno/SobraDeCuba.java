package com.suxberger.erp.servidor.producao.interno;

import com.suxberger.erp.contrato.producao.DestinoSobra;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** O que voltou de uma cuba ao fim do serviço, e para onde foi (lixo ou dia seguinte). */
@Entity
@Table(name = "producao_sobra")
class SobraDeCuba extends EntidadeBase {

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false)
    private UUID preparacaoId;

    @Column(nullable = false)
    private String cuba;

    @Column(nullable = false)
    private BigDecimal kg;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DestinoSobra destino;

    @Column(nullable = false)
    private UUID operadorId;

    @Column(nullable = false)
    private Instant registradoEm;

    protected SobraDeCuba() {}

    /**
     * A sobra de uma preparação no dia não pode passar do que foi produzido dela (sem os lançamentos cancelados).
     *
     * @param produzidoKg total produzido da preparação no dia
     * @param sobrasKg sobras dela já registradas no dia
     */
    static SobraDeCuba registrar(
            LocalDate data,
            LocalDate hoje,
            Preparacao preparacao,
            String cuba,
            BigDecimal kg,
            DestinoSobra destino,
            BigDecimal produzidoKg,
            BigDecimal sobrasKg,
            UUID operador,
            Instant quando) {
        if (data.isAfter(hoje)) {
            throw LancamentoDeProducao.invalida("Não é possível registrar sobra de um dia que ainda não chegou.");
        }
        if (cuba == null || cuba.isBlank()) {
            throw LancamentoDeProducao.invalida("Identifique a cuba.");
        }
        if (kg.signum() <= 0) {
            throw LancamentoDeProducao.invalida("Informe o peso da sobra.");
        }
        if (sobrasKg.add(kg).compareTo(produzidoKg) > 0) {
            throw LancamentoDeProducao.invalida(
                    "A sobra de \"" + preparacao.getNome() + "\" passaria do produzido no dia ("
                            + produzidoKg.stripTrailingZeros().toPlainString()
                            + " kg). Confira o peso ou lance a produção antes.");
        }
        SobraDeCuba sobra = new SobraDeCuba();
        sobra.data = data;
        sobra.preparacaoId = preparacao.getId();
        sobra.cuba = cuba.strip();
        sobra.kg = kg.setScale(3, RoundingMode.HALF_UP);
        sobra.destino = destino;
        sobra.operadorId = operador;
        sobra.registradoEm = quando;
        return sobra;
    }

    LocalDate getData() {
        return data;
    }

    UUID getPreparacaoId() {
        return preparacaoId;
    }

    String getCuba() {
        return cuba;
    }

    BigDecimal getKg() {
        return kg;
    }

    DestinoSobra getDestino() {
        return destino;
    }

    UUID getOperadorId() {
        return operadorId;
    }

    Instant getRegistradoEm() {
        return registradoEm;
    }
}
