package com.suxberger.erp.terminal.hardware;

import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.ModoImpressao;
import com.suxberger.erp.hardware.balanca.Balanca;
import com.suxberger.erp.hardware.impressao.ImpressoraA4;

/** Cria os dispositivos a partir da configuração. Separada para os testes contarem as criações. */
public interface FabricaDeDispositivos {

    /** @throws com.suxberger.erp.hardware.ErroDeHardware se o dispositivo não puder ser iniciado */
    Balanca balanca(ConfiguracaoBalanca configuracao);

    com.suxberger.erp.hardware.impressao.Impressora termica(Impressora cadastrada, ModoImpressao modo);

    ImpressoraA4 a4(Impressora cadastrada, ModoImpressao modo);
}
