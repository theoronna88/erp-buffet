package com.suxberger.erp.servidor.suporte;

import com.suxberger.erp.contrato.acesso.CredenciaisTerminal;
import com.suxberger.erp.contrato.acesso.GerarCodigoPareamento;
import com.suxberger.erp.contrato.acesso.UsoDePareamento;
import com.suxberger.erp.servidor.acesso.terminal.PareamentoService;
import java.util.Optional;

/** Cria terminais pareados (e, a partir da etapa 1.5, sessões) para os testes de API. */
public class AcessosDeTeste {

    private final PareamentoService pareamento;

    public AcessosDeTeste(PareamentoService pareamento) {
        this.pareamento = pareamento;
    }

    public TerminalDeTeste novoTerminal() {
        String codigo = pareamento
                .gerar(new GerarCodigoPareamento(DadosDeTeste.nomeUnico("Terminal"), null), Optional.empty())
                .codigo();
        CredenciaisTerminal credenciais = pareamento.usar(codigo, new UsoDePareamento("teste"));
        return new TerminalDeTeste(credenciais.terminalId(), credenciais.chave(), Optional.empty());
    }
}
