package com.suxberger.erp.terminal.conexao;

import com.suxberger.erp.contrato.acesso.ConfiguracaoDoTerminal;
import com.suxberger.erp.contrato.api.VersaoDoSistema;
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
    private final String versaoDoTerminal;
    private final Consumer<VersaoDoSistema> aoPrecisarAtualizar;
    private final Consumer<VersaoDoSistema> aoHaverAtualizacao;

    public ConectorServidor(ClienteApi api, ClienteWs ws, Consumer<ConfiguracaoDoTerminal> aoReceberConfiguracao) {
        this(api, ws, aoReceberConfiguracao, VersaoDoSistema.DESENVOLVIMENTO, versao -> {}, versao -> {});
    }

    /**
     * @param aoPrecisarAtualizar chamado quando o servidor não aceita a versão deste terminal
     * @param aoHaverAtualizacao chamado quando a versão é aceita, mas o servidor tem um instalador mais novo
     */
    public ConectorServidor(
            ClienteApi api,
            ClienteWs ws,
            Consumer<ConfiguracaoDoTerminal> aoReceberConfiguracao,
            String versaoDoTerminal,
            Consumer<VersaoDoSistema> aoPrecisarAtualizar,
            Consumer<VersaoDoSistema> aoHaverAtualizacao) {
        this.api = api;
        this.ws = ws;
        this.aoReceberConfiguracao = aoReceberConfiguracao;
        this.versaoDoTerminal = versaoDoTerminal;
        this.aoPrecisarAtualizar = aoPrecisarAtualizar;
        this.aoHaverAtualizacao = aoHaverAtualizacao;
    }

    @Override
    public void conectar() {
        if (!api.saudavel()) {
            throw new ServidorIndisponivelException("Servidor respondeu, mas não está saudável", null);
        }
        VersaoDoSistema versao = api.get("/api/v1/versao", VersaoDoSistema.class);
        if (!versao.aceita(versaoDoTerminal)) {
            aoPrecisarAtualizar.accept(versao);
            throw new ServidorIndisponivelException(
                    "Versão " + versaoDoTerminal + " incompatível com o servidor " + versao.servidor(), null);
        }
        if (versao.temAtualizacaoPara(versaoDoTerminal)) {
            aoHaverAtualizacao.accept(versao);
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
