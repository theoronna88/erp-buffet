package com.suxberger.erp.contrato.acesso;

import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * {@code POST /api/v1/pareamentos}.
 *
 * @param nomeTerminal nome do terminal novo; ignorado ao substituir a máquina
 * @param terminalId para "substituir máquina": o PC novo assume este terminal e a configuração dele; {@code null}
 *     para um terminal novo
 */
public record GerarCodigoPareamento(@Size(max = 60) String nomeTerminal, UUID terminalId) {}
