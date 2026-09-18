package com.suxberger.erp.terminal.telas.terminais;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.contrato.hardware.TesteHardware;
import com.suxberger.erp.contrato.hardware.TipoTesteHardware;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Operações da tela "Terminais e hardware". Bloqueantes: chame fora da thread do JavaFX. */
public interface ServicoDeTerminais {

    List<Terminal> terminais();

    void revogar(UUID terminalId);

    Terminal alterar(UUID terminalId, AlterarTerminal alteracao);

    List<Impressora> impressoras(Optional<UUID> utilizaveisPor);

    Impressora salvarImpressora(Optional<UUID> id, SalvarImpressora dados);

    void excluirImpressora(UUID id);

    TesteHardware solicitarTeste(UUID terminalId, TipoTesteHardware tipo);

    TesteHardware consultarTeste(UUID terminalId, UUID testeId);
}
