package com.suxberger.erp.terminal.hardware;

import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.ModoImpressao;
import com.suxberger.erp.hardware.ErroDeHardware;
import com.suxberger.erp.hardware.balanca.Balanca;
import com.suxberger.erp.hardware.balanca.BalancaSimulada;
import com.suxberger.erp.hardware.balanca.CicloDePesagemSimulado;
import com.suxberger.erp.hardware.impressao.ImpressoraA4;
import com.suxberger.erp.hardware.impressao.ImpressoraA4Arquivo;
import com.suxberger.erp.hardware.impressao.ImpressoraArquivo;
import java.nio.file.Path;
import java.time.Duration;

/**
 * Dispositivos disponíveis nesta fase: balança e impressoras simuladas. Os reais (Toledo Prt1, ESC/POS, A4) entram
 * na fase de hardware real; até lá, configurá-los resulta em estado de erro, sem derrubar o aplicativo.
 */
public class FabricaPadrao implements FabricaDeDispositivos {

    private final Path pastaDeImpressoes;

    public FabricaPadrao(Path pastaDeImpressoes) {
        this.pastaDeImpressoes = pastaDeImpressoes;
    }

    @Override
    public Balanca balanca(ConfiguracaoBalanca configuracao) {
        return switch (configuracao.tipo()) {
            case SIMULADA ->
                new BalancaSimulada(
                        new CicloDePesagemSimulado(
                                configuracao.pesosSimuladosGramas(),
                                configuracao.semente(),
                                configuracao.chanceErro(),
                                CicloDePesagemSimulado.Duracoes.PADRAO),
                        Duration.ofMillis(configuracao.intervaloLeituraMs()));
            case TOLEDO_PRT1 -> throw new ErroDeHardware("Balança Toledo Prt1 ainda não integrada nesta versão.");
            case NENHUMA -> throw new IllegalArgumentException("Sem balança configurada");
        };
    }

    @Override
    public com.suxberger.erp.hardware.impressao.Impressora termica(Impressora cadastrada, ModoImpressao modo) {
        if (modo == ModoImpressao.REAL) {
            throw new ErroDeHardware("Impressão real ainda não integrada nesta versão.");
        }
        return new ImpressoraArquivo(pastaDeImpressoes, cadastrada.nome(), cadastrada.colunas());
    }

    @Override
    public ImpressoraA4 a4(Impressora cadastrada, ModoImpressao modo) {
        if (modo == ModoImpressao.REAL) {
            throw new ErroDeHardware("Impressão A4 real ainda não integrada nesta versão.");
        }
        return new ImpressoraA4Arquivo(pastaDeImpressoes, cadastrada.nome());
    }
}
