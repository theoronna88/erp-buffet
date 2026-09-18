package com.suxberger.erp.servidor.financeiro.interno;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.financeiro.StatusSessaoCaixa;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.plataforma.persistencia.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

/** Período entre a abertura e o fechamento do caixa de um terminal, com fundo de troco. */
@Entity
@Table(name = "financeiro_sessao_caixa")
class SessaoDeCaixa extends EntidadeBase {

    @Column(nullable = false)
    private UUID terminalId;

    @Column(nullable = false)
    private UUID operadorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusSessaoCaixa status;

    @Column(nullable = false)
    private Instant abertaEm;

    private Instant fechadaEm;
    private UUID fechadaPorOperadorId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal fundoTroco;

    protected SessaoDeCaixa() {}

    SessaoDeCaixa(UUID terminalId, UUID operadorId, BigDecimal fundoTroco, Instant quando) {
        this.terminalId = terminalId;
        this.operadorId = operadorId;
        this.fundoTroco = fundoTroco.setScale(2, RoundingMode.HALF_UP);
        this.abertaEm = quando;
        this.status = StatusSessaoCaixa.ABERTA;
    }

    void exigirAbertaNo(UUID terminal) {
        if (status != StatusSessaoCaixa.ABERTA || !terminalId.equals(terminal)) {
            throw new ErroNegocioException(
                    CodigoErro.CAIXA_FECHADO, "Esta sessão de caixa não está aberta neste terminal.");
        }
    }

    void fechar(UUID operador, Instant quando) {
        status = StatusSessaoCaixa.FECHADA;
        fechadaEm = quando;
        fechadaPorOperadorId = operador;
    }

    /** O caixa não bateu: fica esperando o gerente. Nenhuma venda entra (não está mais aberta). */
    void aguardarAprovacao(UUID operador, Instant quando) {
        status = StatusSessaoCaixa.AGUARDANDO_APROVACAO;
        fechadaEm = quando;
        fechadaPorOperadorId = operador;
    }

    void exigirAguardandoAprovacao() {
        if (status != StatusSessaoCaixa.AGUARDANDO_APROVACAO) {
            throw new ErroNegocioException(
                    CodigoErro.REQUISICAO_INVALIDA, "Este fechamento de caixa não está aguardando aprovação.");
        }
    }

    void concluirAprovacao() {
        status = StatusSessaoCaixa.FECHADA;
    }

    UUID getTerminalId() {
        return terminalId;
    }

    UUID getOperadorId() {
        return operadorId;
    }

    StatusSessaoCaixa getStatus() {
        return status;
    }

    Instant getAbertaEm() {
        return abertaEm;
    }

    Instant getFechadaEm() {
        return fechadaEm;
    }

    BigDecimal getFundoTroco() {
        return fundoTroco;
    }
}
