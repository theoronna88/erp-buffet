package com.suxberger.erp.servidor.acesso.operador;

import com.suxberger.erp.contrato.acesso.SalvarOperador;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.papel.PapelService;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cadastro de operadores. O login é só pelo PIN, então o PIN identifica o operador e precisa ser único entre os
 * ativos. O PIN fica em BCrypt; a busca compara com cada operador ativo (poucas dezenas por restaurante).
 */
@Service
@Transactional
public class OperadorService {

    private final OperadorRepository operadores;
    private final PapelService papeis;
    private final PasswordEncoder codificador;
    private final ApplicationEventPublisher eventos;

    OperadorService(
            OperadorRepository operadores,
            PapelService papeis,
            PasswordEncoder codificador,
            ApplicationEventPublisher eventos) {
        this.operadores = operadores;
        this.papeis = papeis;
        this.codificador = codificador;
        this.eventos = eventos;
    }

    @Transactional(readOnly = true)
    public List<com.suxberger.erp.contrato.acesso.Operador> listar() {
        return operadores.findAllByOrderByNomeAsc().stream()
                .map(OperadorService::paraDto)
                .toList();
    }

    public com.suxberger.erp.contrato.acesso.Operador criar(SalvarOperador dados) {
        if (dados.pin() == null) {
            throw new ErroNegocioException(CodigoErro.REQUISICAO_INVALIDA, "Informe o PIN do novo operador.");
        }
        exigirPapeisExistentes(dados);
        exigirPinLivre(dados.pin(), null);
        Operador operador = new Operador(dados.nome(), codificador.encode(dados.pin()), dados.ativo(), dados.papeis());
        return paraDto(operadores.save(operador));
    }

    public com.suxberger.erp.contrato.acesso.Operador alterar(UUID id, SalvarOperador dados) {
        Operador operador = operadores
                .findById(id)
                .orElseThrow(
                        () -> new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Operador não encontrado."));
        exigirPapeisExistentes(dados);
        if (dados.pin() != null) {
            exigirPinLivre(dados.pin(), id);
            operador.trocarPin(codificador.encode(dados.pin()));
        }
        operador.alterar(dados.nome(), dados.ativo(), dados.papeis());
        eventos.publishEvent(new OperadorAlterado(id));
        return paraDto(operador);
    }

    @Transactional(readOnly = true)
    public Set<UUID> papeisDe(UUID id) {
        return operadores
                .findById(id)
                .map(o -> Set.copyOf(o.getPapeis()))
                .orElseThrow(
                        () -> new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Operador não encontrado."));
    }

    /** O operador ativo dono do PIN, se houver. */
    @Transactional(readOnly = true)
    public Optional<Operador> porPin(String pin) {
        return operadores.findAllByAtivoTrue().stream()
                .filter(o -> codificador.matches(pin, o.getPinHash()))
                .findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<Operador> ativo(UUID id) {
        return operadores.findById(id).filter(Operador::isAtivo);
    }

    @Transactional(readOnly = true)
    public boolean existeAlgum() {
        return operadores.count() > 0;
    }

    private void exigirPinLivre(String pin, UUID idAtual) {
        porPin(pin).filter(o -> !o.getId().equals(idAtual)).ifPresent(o -> {
            throw new ErroNegocioException(CodigoErro.PIN_EM_USO, "Este PIN já é usado por outro operador.");
        });
    }

    private void exigirPapeisExistentes(SalvarOperador dados) {
        if (!papeis.todosExistem(dados.papeis())) {
            throw new ErroNegocioException(CodigoErro.REQUISICAO_INVALIDA, "Papel inexistente.");
        }
    }

    static com.suxberger.erp.contrato.acesso.Operador paraDto(Operador operador) {
        return new com.suxberger.erp.contrato.acesso.Operador(
                operador.getId(), operador.getNome(), operador.isAtivo(), operador.getPapeis());
    }
}
