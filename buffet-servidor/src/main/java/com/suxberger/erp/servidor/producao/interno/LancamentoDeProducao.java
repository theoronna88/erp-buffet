package com.suxberger.erp.servidor.producao.interno;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Produção de uma preparação num dia (uma panela, uma reposição). O custo é o valor dos insumos baixados no momento
 * do lançamento. Nada se apaga: um lançamento errado é cancelado, com motivo e autorização, e a baixa é estornada.
 */
@Entity
@Table(name = "producao_lancamento")
class LancamentoDeProducao extends EntidadeBase {

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false)
    private UUID preparacaoId;

    @Column(nullable = false)
    private BigDecimal kg;

    @Column(nullable = false)
    private BigDecimal custo = BigDecimal.ZERO.setScale(2);

    @Column(nullable = false)
    private UUID operadorId;

    @Column(nullable = false)
    private Instant registradoEm;

    @Column(nullable = false)
    private boolean cancelado;

    private Instant canceladoEm;
    private UUID canceladoPorId;
    private UUID autorizadoPorId;
    private String motivoCancelamento;

    protected LancamentoDeProducao() {}

    private LancamentoDeProducao(LocalDate data, UUID preparacaoId, BigDecimal kg, UUID operadorId, Instant quando) {
        this.data = data;
        this.preparacaoId = preparacaoId;
        this.kg = kg;
        this.operadorId = operadorId;
        this.registradoEm = quando;
    }

    /** Só preparação ativa, quantidade positiva e dia que já começou (lançar atrasado pode; adiantado, não). */
    static LancamentoDeProducao registrar(
            Preparacao preparacao, LocalDate data, LocalDate hoje, BigDecimal kg, UUID operador, Instant quando) {
        if (!preparacao.isAtiva()) {
            throw invalida("A preparação \"" + preparacao.getNome() + "\" está inativa.");
        }
        if (kg.signum() <= 0) {
            throw invalida("Informe quantos kg foram produzidos.");
        }
        if (data.isAfter(hoje)) {
            throw invalida("Não é possível lançar produção de um dia que ainda não chegou.");
        }
        return new LancamentoDeProducao(
                data, preparacao.getId(), kg.setScale(3, RoundingMode.HALF_UP), operador, quando);
    }

    void definirCusto(BigDecimal valorBaixado) {
        this.custo = valorBaixado.setScale(2, RoundingMode.HALF_UP);
    }

    void cancelar(String motivo, UUID operador, Optional<UUID> autorizador, Instant quando) {
        if (cancelado) {
            throw invalida("Este lançamento já foi cancelado.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw invalida("Informe o motivo do cancelamento.");
        }
        cancelado = true;
        canceladoEm = quando;
        canceladoPorId = operador;
        autorizadoPorId = autorizador.orElse(null);
        motivoCancelamento = motivo.strip();
    }

    LocalDate getData() {
        return data;
    }

    UUID getPreparacaoId() {
        return preparacaoId;
    }

    BigDecimal getKg() {
        return kg;
    }

    BigDecimal getCusto() {
        return custo;
    }

    UUID getOperadorId() {
        return operadorId;
    }

    Instant getRegistradoEm() {
        return registradoEm;
    }

    boolean isCancelado() {
        return cancelado;
    }

    String getMotivoCancelamento() {
        return motivoCancelamento;
    }

    static ErroNegocioException invalida(String mensagem) {
        return new ErroNegocioException(CodigoErro.PRODUCAO_INVALIDA, mensagem);
    }
}
