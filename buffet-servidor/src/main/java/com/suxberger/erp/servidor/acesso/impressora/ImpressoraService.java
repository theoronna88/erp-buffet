package com.suxberger.erp.servidor.acesso.impressora;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.contrato.hardware.TipoImpressora;
import com.suxberger.erp.servidor.acesso.terminal.TerminalRepository;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ImpressoraService {

    private final ImpressoraRepository impressoras;
    private final TerminalRepository terminais;
    private final ApplicationEventPublisher eventos;

    ImpressoraService(
            ImpressoraRepository impressoras, TerminalRepository terminais, ApplicationEventPublisher eventos) {
        this.impressoras = impressoras;
        this.terminais = terminais;
        this.eventos = eventos;
    }

    /** Todas, ou só as que o terminal pode usar (as de rede e a USB-serial ligada nele). */
    @Transactional(readOnly = true)
    public List<com.suxberger.erp.contrato.hardware.Impressora> listar(Optional<UUID> utilizaveisPor) {
        return impressoras.findAllByOrderByNomeAsc().stream()
                .filter(i -> utilizaveisPor.map(i::utilizavelPor).orElse(true))
                .map(Impressora::paraDto)
                .toList();
    }

    public com.suxberger.erp.contrato.hardware.Impressora criar(SalvarImpressora dados) {
        validar(dados, null);
        return impressoras.save(new Impressora(dados)).paraDto();
    }

    public com.suxberger.erp.contrato.hardware.Impressora alterar(UUID id, SalvarImpressora dados) {
        Impressora impressora = buscar(id);
        validar(dados, id);
        impressora.alterar(dados);
        eventos.publishEvent(new ImpressoraAlterada(id));
        return impressora.paraDto();
    }

    public void excluir(UUID id) {
        if (terminaisQueUsam(id).findAny().isPresent()) {
            throw new ErroNegocioException(
                    CodigoErro.IMPRESSORA_EM_USO,
                    "A impressora está configurada em terminais. Troque a impressora deles antes.");
        }
        impressoras.delete(buscar(id));
    }

    @Transactional(readOnly = true)
    public Map<UUID, Impressora> porId(Collection<UUID> ids) {
        return impressoras.findAllById(ids).stream().collect(Collectors.toMap(Impressora::getId, Function.identity()));
    }

    /** Terminais cuja configuração referencia a impressora (em qualquer finalidade ou na gaveta). */
    @Transactional(readOnly = true)
    public Stream<UUID> terminaisQueUsam(UUID impressoraId) {
        return terminais.findAll().stream()
                .filter(t -> {
                    ConfiguracaoHardware c = t.getConfiguracaoHardware();
                    return Stream.of(
                                    c.impressao().comprovante(),
                                    c.impressao().ticketPesagem(),
                                    c.impressao().documentoA4(),
                                    c.gaveta().impressoraId())
                            .anyMatch(impressoraId::equals);
                })
                .map(t -> t.getId())
                .toList()
                .stream();
    }

    private Impressora buscar(UUID id) {
        return impressoras
                .findById(id)
                .orElseThrow(() ->
                        new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Impressora não encontrada."));
    }

    private void validar(SalvarImpressora dados, UUID id) {
        if (impressoras.existsByNomeIgnoreCaseAndIdNot(dados.nome().strip(), id == null ? new UUID(0, 0) : id)) {
            throw new ErroNegocioException(CodigoErro.NOME_EM_USO, "Já existe uma impressora com esse nome.");
        }
        switch (dados.tipo()) {
            case TERMICA_REDE, A4 -> exigir(vazio(dados.ip()), "Informe o IP fixo da impressora.");
            case TERMICA_SERIAL -> {
                exigir(dados.terminalId() == null, "Informe o terminal onde a impressora USB está ligada.");
                exigir(!terminais.existsById(dados.terminalId()), "Terminal da impressora não encontrado.");
                exigir(vazio(dados.portaSerial()), "Informe a porta COM da impressora USB.");
            }
        }
        exigir(dados.tipo() == TipoImpressora.A4 && dados.temGaveta(), "Impressora A4 não abre gaveta.");
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }

    private static void exigir(boolean problema, String mensagem) {
        if (problema) {
            throw new ErroNegocioException(CodigoErro.CONFIGURACAO_INVALIDA, mensagem);
        }
    }
}
