package com.suxberger.erp.contrato.acesso;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Pareamento feito pelo técnico no terminal novo (seção 9.5 do plano, revisada): senha de instalação do restaurante e
 * nome do terminal.
 *
 * @param nomeTerminal nome do terminal novo; ignorado ao substituir a máquina
 * @param substituirTerminalId para "substituir máquina": o PC novo assume este terminal e a configuração dele;
 *     {@code null} para um terminal novo (conta na licença)
 */
public record ParearTerminal(
        @NotBlank @Size(max = 200) String senhaInstalacao,
        @Size(max = 60) String nomeTerminal,
        UUID substituirTerminalId,
        @Size(max = 40) String versaoApp) {}
