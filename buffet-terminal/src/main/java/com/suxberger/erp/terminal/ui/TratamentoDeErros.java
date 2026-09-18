package com.suxberger.erp.terminal.ui;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.terminal.api.ErroApiException;
import com.suxberger.erp.terminal.api.ServidorIndisponivelException;
import java.util.Optional;

/**
 * Decide o que fazer com um erro vindo do servidor. Terminal revogado volta ao pareamento; sessão encerrada volta ao
 * login; servidor fora do ar fica com o monitor de conexão. O resto vira mensagem ao operador.
 */
public class TratamentoDeErros {

    private final Runnable voltarAoPareamento;
    private final Runnable voltarAoLogin;

    public TratamentoDeErros(Runnable voltarAoPareamento, Runnable voltarAoLogin) {
        this.voltarAoPareamento = voltarAoPareamento;
        this.voltarAoLogin = voltarAoLogin;
    }

    public static TratamentoDeErros soMensagens() {
        return new TratamentoDeErros(() -> {}, () -> {});
    }

    /** Mensagem para mostrar ao operador, ou vazio se o erro já foi tratado pela navegação ou pela conexão. */
    public Optional<String> tratar(Throwable erro) {
        if (erro instanceof ServidorIndisponivelException) {
            return Optional.empty();
        }
        if (erro instanceof ErroApiException api) {
            if (CodigoErro.TERMINAL_NAO_AUTORIZADO.name().equals(api.codigo())) {
                voltarAoPareamento.run();
                return Optional.empty();
            }
            if (CodigoErro.SESSAO_NECESSARIA.name().equals(api.codigo())) {
                voltarAoLogin.run();
                return Optional.of(Mensagens.de(erro));
            }
        }
        return Optional.of(Mensagens.de(erro));
    }
}
