package com.suxberger.erp.terminal.ui;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.terminal.api.ErroApiException;
import com.suxberger.erp.terminal.api.ServidorIndisponivelException;
import java.util.Map;

/** Mensagens ao operador: em português, curtas e sem jargão técnico (seção 15.2 do plano). */
public final class Mensagens {

    private static final Map<String, String> POR_CODIGO = Map.ofEntries(
            Map.entry(CodigoErro.PIN_INVALIDO.name(), "PIN não reconhecido."),
            Map.entry(CodigoErro.SEM_PERMISSAO.name(), "Você não tem permissão para esta ação."),
            Map.entry(CodigoErro.AUTORIZACAO_NEGADA.name(), "Autorização recusada."),
            Map.entry(CodigoErro.SESSAO_NECESSARIA.name(), "Sessão encerrada. Entre com o PIN de novo."),
            Map.entry(CodigoErro.TERMINAL_NAO_AUTORIZADO.name(), "Este terminal precisa ser pareado de novo."),
            Map.entry(CodigoErro.REGISTRO_ALTERADO.name(), "Os dados mudaram em outro terminal. Tente de novo."),
            Map.entry(CodigoErro.ERRO_INTERNO.name(), "Erro no servidor. Tente de novo ou chame o suporte."));

    private Mensagens() {}

    public static String de(Throwable erro) {
        if (erro instanceof ErroApiException api) {
            String conhecida = POR_CODIGO.get(api.codigo());
            if (conhecida != null) {
                return conhecida;
            }
            if (!api.problema().campos().isEmpty()) {
                return "Confira os campos: "
                        + String.join(
                                ", ",
                                api.problema().campos().stream()
                                        .map(c -> c.campo() + " (" + c.mensagem() + ")")
                                        .toList());
            }
            return api.problema().detail() != null ? api.problema().detail() : "Operação recusada pelo servidor.";
        }
        if (erro instanceof ServidorIndisponivelException) {
            return "Servidor indisponível.";
        }
        return "Erro inesperado: " + erro.getMessage();
    }
}
