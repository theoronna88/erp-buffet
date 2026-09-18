package com.suxberger.erp.terminal.telas.terminais;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.CodigoPareamento;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Operações da tela "Terminais e hardware". Bloqueantes: chame fora da thread do JavaFX. */
public interface ServicoDeTerminais {

    List<Terminal> terminais();

    /** @param substituir terminal cuja máquina será substituída; vazio para um terminal novo */
    CodigoPareamento gerarCodigo(String nomeTerminal, Optional<UUID> substituir);

    void revogar(UUID terminalId);

    Terminal alterar(UUID terminalId, AlterarTerminal alteracao);

    List<Impressora> impressoras(Optional<UUID> utilizaveisPor);

    Impressora salvarImpressora(Optional<UUID> id, SalvarImpressora dados);

    void excluirImpressora(UUID id);
}
