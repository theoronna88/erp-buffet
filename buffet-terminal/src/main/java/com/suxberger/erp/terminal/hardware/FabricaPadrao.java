package com.suxberger.erp.terminal.hardware;

import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.ModoImpressao;
import com.suxberger.erp.hardware.ErroDeHardware;
import com.suxberger.erp.hardware.balanca.Balanca;
import com.suxberger.erp.hardware.balanca.BalancaSerial;
import com.suxberger.erp.hardware.balanca.BalancaSimulada;
import com.suxberger.erp.hardware.balanca.CicloDePesagemSimulado;
import com.suxberger.erp.hardware.impressao.ImpressoraA4;
import com.suxberger.erp.hardware.impressao.ImpressoraA4Arquivo;
import com.suxberger.erp.hardware.impressao.ImpressoraArquivo;
import com.suxberger.erp.hardware.impressao.ImpressoraEscPosRede;
import com.suxberger.erp.hardware.impressao.ImpressoraEscPosSerial;
import java.nio.file.Path;
import java.time.Duration;

/**
 * Cria os dispositivos da configuração. Balanças Toledo Prt1 e Urano pela porta serial; térmicas reais: ESC/POS por rede (IP
 * fixo) ou pela porta COM do driver USB. A A4 real ainda não está integrada: configurá-la resulta em estado de erro,
 * sem derrubar o aplicativo.
 */
public class FabricaPadrao implements FabricaDeDispositivos {

    private static final int PORTA_RAW = 9100;
    private static final int BAUD_PADRAO = 9600;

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
            case TOLEDO_PRT1 -> BalancaSerial.toledoPrt1(configuracao.porta(), configuracao.baud());
            case URANO -> BalancaSerial.urano(configuracao.porta(), configuracao.baud());
            case NENHUMA -> throw new IllegalArgumentException("Sem balança configurada");
        };
    }

    @Override
    public com.suxberger.erp.hardware.impressao.Impressora termica(Impressora cadastrada, ModoImpressao modo) {
        if (modo == ModoImpressao.REAL) {
            return switch (cadastrada.tipo()) {
                case TERMICA_REDE ->
                    new ImpressoraEscPosRede(
                            cadastrada.nome(),
                            cadastrada.ip(),
                            cadastrada.porta() == null ? PORTA_RAW : cadastrada.porta(),
                            cadastrada.colunas(),
                            cadastrada.cortarPapel());
                case TERMICA_SERIAL ->
                    new ImpressoraEscPosSerial(
                            cadastrada.nome(),
                            cadastrada.portaSerial(),
                            cadastrada.baud() == null ? BAUD_PADRAO : cadastrada.baud(),
                            cadastrada.colunas(),
                            cadastrada.cortarPapel());
                case A4 -> throw new ErroDeHardware(cadastrada.nome() + " é A4, não térmica.");
            };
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
