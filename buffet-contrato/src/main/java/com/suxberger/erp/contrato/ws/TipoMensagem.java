package com.suxberger.erp.contrato.ws;

/** Tipos de mensagem do WebSocket {@code /ws} (seção 9.8 do plano). */
public enum TipoMensagem {
    /** Terminal → servidor: sinal de vida. */
    PING,
    /** Servidor → terminal: resposta ao {@link #PING}. */
    PONG,
    COMANDA_ALTERADA,
    COMANDA_FECHADA,
    CATALOGO_ALTERADO,
    SESSAO_ENCERRADA,
    CONFIG_TERMINAL_ALTERADA,
    TESTE_HARDWARE_SOLICITADO,
    /** Um caixa não bateu e espera a aprovação de um gerente. */
    CAIXA_AGUARDANDO_APROVACAO,
    /** O gerente aprovou ou corrigiu o fechamento (o terminal do caixa imprime o relatório e libera a tela). */
    CAIXA_FECHAMENTO_DECIDIDO,
    /** Licença nova instalada: os terminais consultam a situação de novo. */
    LICENCA_ALTERADA
}
