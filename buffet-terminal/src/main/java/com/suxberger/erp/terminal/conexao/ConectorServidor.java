package com.suxberger.erp.terminal.conexao;

import com.suxberger.erp.contrato.acesso.ConfiguracaoDoTerminal;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.terminal.api.ClienteApi;
import com.suxberger.erp.terminal.api.ClienteWs;
import com.suxberger.erp.terminal.api.ErroApiException;
import com.suxberger.erp.terminal.api.ServidorIndisponivelException;
import java.util.function.Consumer;

/**
 * Conecta ao servidor: confere o health, busca a configuração do terminal ({@code /terminais/eu}, que também valida
 * as credenciais) e abre o WebSocket.
 */
public class ConectorServidor implements Conector {

    private final ClienteApi api;
    private final ClienteWs ws;
    private final Consumer<ConfiguracaoDoTerminal> aoReceberConfiguracao;

    public ConectorServidor(ClienteApi api, ClienteWs ws, Consumer<ConfiguracaoDoTerminal> aoReceberConfiguracao) {
        this.api = api;
        this.ws = ws;
        this.aoReceberConfiguracao = aoReceberConfiguracao;
    }

    @Override
    public void conectar() {
        if (!api.saudavel()) {
            throw new ServidorIndisponivelException("Servidor respondeu, mas não está saudável", null);
        }
        ConfiguracaoDoTerminal configuracao;
        try {
            configuracao = api.get("/api/v1/terminais/eu", ConfiguracaoDoTerminal.class);
        } catch (ErroApiException e) {
            if (CodigoErro.TERMINAL_NAO_AUTORIZADO.name().equals(e.codigo())) {
                throw new ConexaoRecusadaException("Terminal não reconhecido pelo servidor", e);
            }
            throw e;
        }
        aoReceberConfiguracao.accept(configuracao);
        ws.conectar();
    }

    @Override
    public void desconectar() {
        ws.desconectar();
    }
}
