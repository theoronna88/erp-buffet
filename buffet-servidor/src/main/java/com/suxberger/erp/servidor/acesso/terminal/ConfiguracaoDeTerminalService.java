package com.suxberger.erp.servidor.acesso.terminal;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.ConfiguracaoDoTerminal;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.HardwareDetectado;
import com.suxberger.erp.contrato.hardware.ModoImpressao;
import com.suxberger.erp.contrato.hardware.TipoBalanca;
import com.suxberger.erp.contrato.hardware.TipoImpressora;
import com.suxberger.erp.servidor.acesso.impressora.Impressora;
import com.suxberger.erp.servidor.acesso.impressora.ImpressoraService;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Configuração de hardware de cada terminal, guardada no servidor (decisão D16): editável de qualquer máquina e
 * aplicada a quente no terminal de destino.
 */
@Service
@Transactional
public class ConfiguracaoDeTerminalService {

    private final TerminalService terminais;
    private final ImpressoraService impressoras;
    private final ApplicationEventPublisher eventos;
    private final ModoImpressao modoImpressao;

    ConfiguracaoDeTerminalService(
            TerminalService terminais,
            ImpressoraService impressoras,
            ApplicationEventPublisher eventos,
            @Value("${buffet.impressao.modo:SIMULADA}") ModoImpressao modoImpressao) {
        this.terminais = terminais;
        this.impressoras = impressoras;
        this.eventos = eventos;
        this.modoImpressao = modoImpressao;
    }

    /** O que o próprio terminal precisa: configuração e as impressoras que ela referencia, já resolvidas. */
    @Transactional(readOnly = true)
    public ConfiguracaoDoTerminal doTerminal(UUID terminalId) {
        Terminal terminal = terminais.buscar(terminalId);
        ConfiguracaoHardware configuracao = terminal.getConfiguracaoHardware();
        List<com.suxberger.erp.contrato.hardware.Impressora> referenciadas =
                impressoras.porId(referenciadas(configuracao)).values().stream()
                        .map(Impressora::paraDto)
                        .toList();
        return new ConfiguracaoDoTerminal(
                terminal.getId(),
                terminal.getNome(),
                terminal.getTelaInicial(),
                configuracao,
                referenciadas,
                modoImpressao);
    }

    public void informarHardwareDetectado(UUID terminalId, HardwareDetectado detectado) {
        terminais.buscar(terminalId).informarHardwareDetectado(detectado);
    }

    @Transactional(readOnly = true)
    public com.suxberger.erp.contrato.acesso.Terminal configuracao(UUID terminalId) {
        return TerminalService.paraDto(terminais.buscar(terminalId));
    }

    public com.suxberger.erp.contrato.acesso.Terminal alterar(UUID terminalId, AlterarTerminal alteracao) {
        Terminal terminal = terminais.buscar(terminalId);
        validar(terminalId, alteracao.configuracao());
        terminal.alterar(alteracao.nome(), alteracao.telaInicial(), alteracao.configuracao());
        eventos.publishEvent(new ConfiguracaoDeTerminalAlterada(terminalId));
        return TerminalService.paraDto(terminal);
    }

    private void validar(UUID terminalId, ConfiguracaoHardware configuracao) {
        var balanca = configuracao.balanca();
        exigir(
                balanca.tipo() == TipoBalanca.TOLEDO_PRT1
                        && (balanca.porta() == null || balanca.porta().isBlank()),
                "Informe a porta serial da balança.");
        exigir(
                balanca.tipo() == TipoBalanca.SIMULADA
                        && balanca.pesosSimuladosGramas().isEmpty(),
                "Informe ao menos um peso para a balança simulada.");

        Map<UUID, Impressora> porId = impressoras.porId(referenciadas(configuracao));
        var impressao = configuracao.impressao();
        exigirTermica(terminalId, porId, impressao.comprovante(), "comprovante", false);
        exigirTermica(terminalId, porId, impressao.ticketPesagem(), "ticket de pesagem", false);
        exigirTermica(terminalId, porId, configuracao.gaveta().impressoraId(), "gaveta", true);
        if (impressao.documentoA4() != null) {
            Impressora a4 = porId.get(impressao.documentoA4());
            exigir(a4 == null || !a4.isAtiva(), "Impressora do documento A4 não encontrada ou inativa.");
            exigir(a4.getTipo() != TipoImpressora.A4, "O documento A4 exige uma impressora A4.");
        }
    }

    private static void exigirTermica(
            UUID terminalId, Map<UUID, Impressora> porId, UUID id, String finalidade, boolean gaveta) {
        if (id == null) {
            return;
        }
        Impressora impressora = porId.get(id);
        exigir(impressora == null, "Impressora de " + finalidade + " não encontrada.");
        exigir(!impressora.getTipo().termica(), "A finalidade " + finalidade + " exige uma impressora térmica.");
        exigir(
                !impressora.utilizavelPor(terminalId),
                "A impressora \"" + impressora.getNome() + "\" está inativa ou ligada em outro terminal.");
        exigir(gaveta && !impressora.isTemGaveta(), "A impressora \"" + impressora.getNome() + "\" não tem gaveta.");
    }

    private static Set<UUID> referenciadas(ConfiguracaoHardware c) {
        return Stream.of(
                        c.impressao().comprovante(),
                        c.impressao().ticketPesagem(),
                        c.impressao().documentoA4(),
                        c.gaveta().impressoraId())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private static void exigir(boolean problema, String mensagem) {
        if (problema) {
            throw new ErroNegocioException(CodigoErro.CONFIGURACAO_INVALIDA, mensagem);
        }
    }
}
