package com.suxberger.erp.servidor.suporte;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.GerarCodigoPareamento;
import com.suxberger.erp.contrato.acesso.Operador;
import com.suxberger.erp.contrato.acesso.SalvarOperador;
import com.suxberger.erp.contrato.acesso.UsoDePareamento;
import com.suxberger.erp.servidor.acesso.operador.OperadorService;
import com.suxberger.erp.servidor.acesso.sessao.SessaoService;
import com.suxberger.erp.servidor.acesso.terminal.PareamentoService;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Cria terminais pareados, operadores e sessões para os testes de API. */
public class AcessosDeTeste {

    public static final UUID BALANCA = UUID.fromString("01920000-0000-7000-8000-000000000001");
    public static final UUID CAIXA = UUID.fromString("01920000-0000-7000-8000-000000000002");
    public static final UUID GERENTE = UUID.fromString("01920000-0000-7000-8000-000000000003");
    public static final UUID SUPORTE = UUID.fromString("01920000-0000-7000-8000-000000000004");

    /** Operador criado para o teste, com o PIN em claro para logar. */
    public record OperadorDeTeste(UUID id, String nome, String pin) {}

    private final PareamentoService pareamento;
    private final OperadorService operadores;
    private final SessaoService sessoes;

    public AcessosDeTeste(PareamentoService pareamento, OperadorService operadores, SessaoService sessoes) {
        this.pareamento = pareamento;
        this.operadores = operadores;
        this.sessoes = sessoes;
    }

    public TerminalDeTeste novoTerminal() {
        String codigo = pareamento
                .gerar(new GerarCodigoPareamento(DadosDeTeste.nomeUnico("Terminal"), null), Optional.empty())
                .codigo();
        CredenciaisTerminal credenciais = pareamento.usar(codigo, new UsoDePareamento("teste"));
        return new TerminalDeTeste(credenciais.terminalId(), credenciais.chave(), Optional.empty());
    }

    public OperadorDeTeste novoOperador(UUID... papeis) {
        String pin = DadosDeTeste.pinUnico();
        String nome = DadosDeTeste.nomeUnico("Operador");
        Operador operador = operadores.criar(new SalvarOperador(nome, pin, true, Set.of(papeis)));
        return new OperadorDeTeste(operador.id(), nome, pin);
    }

    /** Terminal novo com o operador logado. */
    public TerminalDeTeste logado(OperadorDeTeste operador) {
        return logar(novoTerminal(), operador);
    }

    public TerminalDeTeste logar(TerminalDeTeste terminal, OperadorDeTeste operador) {
        return terminal.comSessao(sessoes.entrar(terminal.id(), operador.pin()).token());
    }
}
